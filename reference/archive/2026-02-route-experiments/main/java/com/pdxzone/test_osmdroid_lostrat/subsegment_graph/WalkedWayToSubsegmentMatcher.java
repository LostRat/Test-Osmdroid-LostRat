/*
 * Copyright (c) 2024-2025 LostRat (Ron Ledbury) <ron.ledbury@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * SPDX-License-Identifier: Apache-2.0
 */
package com.pdxzone.test_osmdroid_lostrat.subsegment_graph;

import android.util.Log;

import com.pdxzone.test_osmdroid_lostrat.route_dev.WalkedWay;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Maps ordered {@link WalkedWay} runs to an ordered list of {@link OrientedSegment}s
 * by matching vertex ranges to graph segments on each way.
 *
 * <p>Phase 1: For each walked way, find overlapping SplitSegments sorted by
 * segmentIndex (ascending for forward, descending for reversed walks).
 *
 * <p>Phase 2: Deduplicate parallel routes — when consecutive groups connect
 * the same pair of terminus nodes, keep the one with more track point evidence.
 *
 * <p>Phase 3: Insert short single-hop connectors between consecutive groups
 * to bridge gaps via graph adjacency.
 *
 * <p>Phase 4: Dijkstra gap-fill — scan the assembled result for discontinuities
 * (consecutive segments that don't share a boundary node) and bridge them with
 * the shortest graph path (up to 3 hops / 500 m).
 */
public final class WalkedWayToSubsegmentMatcher {

    private static final String TAG = "SubsegMatcher";

    private final double connectorThresholdMeters;

    /** Default connector threshold: 50 meters. */
    public WalkedWayToSubsegmentMatcher() {
        this(50.0);
    }

    public WalkedWayToSubsegmentMatcher(double connectorThresholdMeters) {
        this.connectorThresholdMeters = connectorThresholdMeters;
    }

    /** A group of oriented segments with the WalkedWay that produced it. */
    private static final class MatchGroup {
        final List<OrientedSegment> segments;
        final WalkedWay walkedWay;

        MatchGroup(List<OrientedSegment> segments, WalkedWay walkedWay) {
            this.segments = segments;
            this.walkedWay = walkedWay;
        }

        /** Entry node of the first segment in this group. */
        TerminusNode entryNode() {
            return segments.get(0).entryNode();
        }

        /** Exit node of the last segment in this group. */
        TerminusNode exitNode() {
            return segments.get(segments.size() - 1).exitNode();
        }

        /** Number of track points in the walked way that produced this group. */
        int trackPointCount() {
            return walkedWay.lastTrkptIndex - walkedWay.firstTrkptIndex + 1;
        }
    }

    /**
     * Produces the ordered list of oriented segments corresponding to the walked ways.
     *
     * @param walkedWays ordered list of runs from WayTraversalIdentifier
     * @param graph      pre-split subsegment graph
     * @return list of OrientedSegments in traversal order (empty if no match)
     */
    public List<OrientedSegment> match(List<WalkedWay> walkedWays,
                                       SubsegmentGraph graph) {
        if (walkedWays == null || walkedWays.isEmpty() || graph == null) {
            return new ArrayList<>();
        }

        Log.i(TAG, "match: processing " + walkedWays.size() + " walked ways");

        // Phase 1: Collect groups of oriented segments per walked way
        List<MatchGroup> groups = new ArrayList<>();

        for (int wi = 0; wi < walkedWays.size(); wi++) {
            WalkedWay w = walkedWays.get(wi);
            Log.i(TAG, "match: [" + wi + "] wayId=" + w.osmId
                    + " vi=" + w.startVertexIndex + "→" + w.endVertexIndex
                    + " trkpts=" + w.firstTrkptIndex + "-" + w.lastTrkptIndex);

            if (w.startVertexIndex < 0 || w.endVertexIndex < 0) {
                Log.d(TAG, "match: [" + wi + "] skipped (vertex index -1)");
                continue;
            }

            int wStart = Math.min(w.startVertexIndex, w.endVertexIndex);
            int wEnd = Math.max(w.startVertexIndex, w.endVertexIndex);
            boolean reversed = w.startVertexIndex > w.endVertexIndex;

            List<SplitSegment> waySegments = graph.getSegmentsByWayId(w.osmId);
            List<SplitSegment> overlapping = new ArrayList<>();
            for (SplitSegment seg : waySegments) {
                if (seg.startVertexIndex <= wEnd && wStart <= seg.endVertexIndex) {
                    overlapping.add(seg);
                }
            }

            // Filter boundary-graze segments: when the walk barely touches the
            // edge of a large segment (e.g. T-intersection pass-through), drop it.
            // Only applies to the first/last segment in the sorted overlap list —
            // interior segments are fully covered by the walk range.
            if (overlapping.size() > 1) {
                // Sort temporarily to identify edge segments
                overlapping.sort(Comparator.comparingInt(s -> s.segmentIndex));
                SplitSegment first = overlapping.get(0);
                SplitSegment last = overlapping.get(overlapping.size() - 1);

                // Check first segment: walk may only graze its high end
                int firstOverlap = Math.min(first.endVertexIndex, wEnd)
                        - Math.max(first.startVertexIndex, wStart) + 1;
                int firstSize = first.endVertexIndex - first.startVertexIndex + 1;
                if (firstOverlap <= 2 && firstSize > 2 * firstOverlap) {
                    Log.d(TAG, "match: [" + wi + "] trimming leading seg="
                            + first.segmentIndex + " of wayId=" + w.osmId
                            + " (boundary graze: overlap=" + firstOverlap
                            + "/" + firstSize + " vertices)");
                    overlapping.remove(0);
                }

                // Check last segment: walk may only graze its low end
                if (!overlapping.isEmpty()) {
                    last = overlapping.get(overlapping.size() - 1);
                    int lastOverlap = Math.min(last.endVertexIndex, wEnd)
                            - Math.max(last.startVertexIndex, wStart) + 1;
                    int lastSize = last.endVertexIndex - last.startVertexIndex + 1;
                    if (lastOverlap <= 2 && lastSize > 2 * lastOverlap) {
                        Log.d(TAG, "match: [" + wi + "] trimming trailing seg="
                                + last.segmentIndex + " of wayId=" + w.osmId
                                + " (boundary graze: overlap=" + lastOverlap
                                + "/" + lastSize + " vertices)");
                        overlapping.remove(overlapping.size() - 1);
                    }
                }
            }

            if (reversed) {
                overlapping.sort(Comparator.comparingInt((SplitSegment s) -> s.segmentIndex).reversed());
            } else {
                overlapping.sort(Comparator.comparingInt(s -> s.segmentIndex));
            }

            List<OrientedSegment> oriented = new ArrayList<>();
            for (SplitSegment seg : overlapping) {
                oriented.add(new OrientedSegment(seg, reversed));
            }

            Log.i(TAG, "match: [" + wi + "] overlapping segments=" + oriented.size()
                    + (reversed ? " (REVERSED)" : " (FORWARD)"));
            for (OrientedSegment os : oriented) {
                Log.i(TAG, "match: [" + wi + "]   " + os);
            }
            if (!oriented.isEmpty()) {
                groups.add(new MatchGroup(oriented, w));
            }
        }

        // Phase 2: Deduplicate parallel routes
        groups = deduplicateParallelRoutes(groups);

        // Phase 3: Assemble result with short connector insertion between groups
        // Only insert connectors when groups are adjacent in the track — if there's
        // a large track point gap, the walker looped elsewhere and the gap is temporal.
        // Exception: very short connectors (< 100 m) are allowed with a larger gap
        // because the walker may have crossed a short segment quickly with few GPS fixes.
        List<OrientedSegment> result = new ArrayList<>();
        for (int i = 0; i < groups.size(); i++) {
            MatchGroup group = groups.get(i);
            result.addAll(group.segments);

            if (i < groups.size() - 1) {
                MatchGroup nextGroup = groups.get(i + 1);
                TerminusNode trailing = group.exitNode();
                TerminusNode leading = nextGroup.entryNode();

                if (trailing.id == leading.id) continue;

                // Find the best connector first, then decide if the gap allows it
                SplitSegment best = findShortestConnector(graph, trailing, leading);

                int trkptGap = nextGroup.walkedWay.firstTrkptIndex
                        - group.walkedWay.lastTrkptIndex;

                // Short connectors (< 100 m) get a relaxed gap threshold because
                // the walker likely crossed them quickly with sparse GPS fixes.
                int maxGap = (best != null && best.lengthMeters < 100.0) ? 20 : 5;

                if (trkptGap > maxGap) {
                    Log.d(TAG, "match: skipping connector between groups "
                            + i + " and " + (i + 1)
                            + " (trkpt gap=" + trkptGap + ", maxGap=" + maxGap + ")");
                    continue;
                }

                if (best != null) {
                    boolean connReversed = (best.endNode.id == trailing.id);
                    result.add(new OrientedSegment(best, connReversed));
                    Log.i(TAG, "match: inserted connector " + best
                            + (connReversed ? " REV" : " FWD")
                            + " between groups " + i + " and " + (i + 1));
                } else {
                    Log.d(TAG, "match: no connector found between groups "
                            + i + " and " + (i + 1));
                }
            }
        }

        Log.i(TAG, "match: Phase 3 done, segments=" + result.size());

        // Phase 4: Dijkstra gap-fill — scan for discontinuities in the result
        // and bridge them with the shortest graph path (max 3 hops, 500 m).
        result = dijkstraGapFill(result, graph);

        Log.i(TAG, "match: done, total segments=" + result.size());
        return result;
    }

    /**
     * Scans the assembled segment list for discontinuities (consecutive segments
     * whose exit/entry nodes don't match) and bridges each gap with the shortest
     * graph path found by Dijkstra, capped at {@code MAX_BRIDGE_HOPS} hops and
     * {@code MAX_BRIDGE_METERS} total distance.
     */
    private static final int MAX_BRIDGE_HOPS = 3;
    private static final double MAX_BRIDGE_METERS = 500.0;

    private List<OrientedSegment> dijkstraGapFill(List<OrientedSegment> segments,
                                                   SubsegmentGraph graph) {
        if (segments.size() < 2) return segments;

        List<OrientedSegment> filled = new ArrayList<>();
        filled.add(segments.get(0));

        for (int i = 1; i < segments.size(); i++) {
            OrientedSegment prev = filled.get(filled.size() - 1);
            OrientedSegment curr = segments.get(i);

            TerminusNode exitNode = prev.exitNode();
            TerminusNode entryNode = curr.entryNode();

            if (exitNode.id != entryNode.id) {
                // Gap detected — try Dijkstra bridge
                List<OrientedSegment> bridge = dijkstraShortestPath(
                        graph, exitNode, entryNode, MAX_BRIDGE_HOPS, MAX_BRIDGE_METERS);
                if (bridge != null) {
                    filled.addAll(bridge);
                    Log.i(TAG, "gapFill: bridged node " + exitNode.id
                            + " → " + entryNode.id + " with " + bridge.size()
                            + " segment(s)");
                } else {
                    Log.d(TAG, "gapFill: no bridge found from node " + exitNode.id
                            + " to " + entryNode.id);
                }
            }
            filled.add(curr);
        }
        return filled;
    }

    /**
     * Dijkstra shortest-path on the SubsegmentGraph from {@code start} to {@code goal},
     * returning an ordered list of OrientedSegments. Returns null if no path exists
     * within the hop/distance limits.
     */
    private List<OrientedSegment> dijkstraShortestPath(SubsegmentGraph graph,
                                                        TerminusNode start,
                                                        TerminusNode goal,
                                                        int maxHops,
                                                        double maxMeters) {
        // Priority queue entry: (totalDistance, nodeId, hops, segment used to reach, reversed)
        // We track the best distance to each node.
        Map<Integer, Double> bestDist = new HashMap<>();
        Map<Integer, int[]> prevInfo = new HashMap<>(); // nodeId → [prevNodeId, segIndex in allSegs, reversed?]
        // Store segments by a local index for backtracking
        List<SplitSegment> allSegs = graph.getAllSegments();
        Map<SplitSegment, Integer> segIndex = new HashMap<>();
        for (int i = 0; i < allSegs.size(); i++) segIndex.put(allSegs.get(i), i);

        // PQ entries: [distance, nodeId, hops]
        PriorityQueue<double[]> pq = new PriorityQueue<>(Comparator.comparingDouble(a -> a[0]));
        pq.offer(new double[]{0.0, start.id, 0});
        bestDist.put(start.id, 0.0);

        Set<Integer> visited = new HashSet<>();

        while (!pq.isEmpty()) {
            double[] entry = pq.poll();
            double dist = entry[0];
            int nodeId = (int) entry[1];
            int hops = (int) entry[2];

            if (visited.contains(nodeId)) continue;
            visited.add(nodeId);

            if (nodeId == goal.id && hops > 0) {
                // Reconstruct path
                List<OrientedSegment> path = new ArrayList<>();
                int cur = goal.id;
                while (prevInfo.containsKey(cur)) {
                    int[] info = prevInfo.get(cur);
                    int prevNode = info[0];
                    SplitSegment seg = allSegs.get(info[1]);
                    boolean rev = info[2] != 0;
                    path.add(new OrientedSegment(seg, rev));
                    cur = prevNode;
                }
                Collections.reverse(path);
                return path;
            }

            if (hops >= maxHops) continue;

            for (SplitSegment seg : graph.getConnectedSegments(nodeId)) {
                TerminusNode other;
                boolean reversed;
                if (seg.startNode.id == nodeId) {
                    other = seg.endNode;
                    reversed = false;
                } else {
                    other = seg.startNode;
                    reversed = true;
                }

                double newDist = dist + seg.lengthMeters;
                if (newDist > maxMeters) continue;
                if (visited.contains(other.id)) continue;

                Double prev = bestDist.get(other.id);
                if (prev == null || newDist < prev) {
                    bestDist.put(other.id, newDist);
                    Integer si = segIndex.get(seg);
                    if (si != null) {
                        prevInfo.put(other.id, new int[]{nodeId, si, reversed ? 1 : 0});
                    }
                    pq.offer(new double[]{newDist, other.id, hops + 1});
                }
            }
        }
        return null; // No path within limits
    }

    /**
     * Removes parallel route duplicates. When two consecutive groups connect
     * the same pair of terminus nodes (same entry and exit), they are alternative
     * routes between the same two points. Keep the one with more track point evidence.
     */
    private List<MatchGroup> deduplicateParallelRoutes(List<MatchGroup> groups) {
        if (groups.size() < 2) return groups;

        List<MatchGroup> result = new ArrayList<>();
        int i = 0;
        while (i < groups.size()) {
            MatchGroup current = groups.get(i);

            // Look ahead for consecutive groups with the same entry/exit node pair
            int j = i + 1;
            while (j < groups.size()) {
                MatchGroup next = groups.get(j);
                if (sameEndpoints(current, next)) {
                    // Parallel route — keep the one with more track points
                    if (next.trackPointCount() > current.trackPointCount()) {
                        Log.i(TAG, "dedup: replacing wayId=" + current.walkedWay.osmId
                                + " (" + current.trackPointCount() + " trkpts)"
                                + " with wayId=" + next.walkedWay.osmId
                                + " (" + next.trackPointCount() + " trkpts)");
                        current = next;
                    } else {
                        Log.i(TAG, "dedup: dropping parallel wayId=" + next.walkedWay.osmId
                                + " (" + next.trackPointCount() + " trkpts)"
                                + " in favor of wayId=" + current.walkedWay.osmId
                                + " (" + current.trackPointCount() + " trkpts)");
                    }
                    j++;
                } else {
                    break;
                }
            }
            result.add(current);
            i = j;
        }

        if (result.size() < groups.size()) {
            Log.i(TAG, "dedup: reduced " + groups.size() + " groups to " + result.size());
        }
        return result;
    }

    /**
     * Two groups are parallel if they connect the same pair of terminus nodes.
     * Checks both directions (A→B and B→A are the same pair).
     */
    private boolean sameEndpoints(MatchGroup a, MatchGroup b) {
        int aEntry = a.entryNode().id;
        int aExit = a.exitNode().id;
        int bEntry = b.entryNode().id;
        int bExit = b.exitNode().id;
        return (aEntry == bEntry && aExit == bExit)
                || (aEntry == bExit && aExit == bEntry);
    }

    private SplitSegment findShortestConnector(SubsegmentGraph graph,
                                               TerminusNode trailing,
                                               TerminusNode leading) {
        SplitSegment best = null;
        for (SplitSegment candidate : graph.getConnectedSegments(trailing.id)) {
            if (candidate.lengthMeters > connectorThresholdMeters) continue;
            int otherNodeId = candidate.opposite(trailing).id;
            if (otherNodeId == leading.id) {
                if (best == null || candidate.lengthMeters < best.lengthMeters) {
                    best = candidate;
                }
            }
        }
        return best;
    }
}
