package com.fluctlight.mc.core.arch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Ways through a building in all three dimensions. A height map knows one floor per place and takes the roof for it;
 * here the road under the bridge and the road on top of it are two different things. Every way says how wide and how
 * high it is, and whether a horse or an upright banner gets through.
 */
public final class RouteGraph {
    public enum Layer {
        /** Top of a wall or of a tower. */
        PARAPET,
        BRIDGE_DECK,
        /** A road with something above it. */
        UNDER_ROAD,
        VALLEY_FLOOR,
        INTERIOR_STAIR,
        /** A room or a passage inside of the walls. */
        INTERIOR,
        /** Plain road on the level of the gate. */
        ROAD
    }

    /** Feet of whoever stands there. */
    public record Node(int id, String name, int x, int y, int z, Layer layer) {
        double distance(double px, double py, double pz) {
            return Math.sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz));
        }
    }

    /**
     * @param width           free blocks from side to side
     * @param headroom        free blocks above the floor
     * @param mountable       a horse gets through at a gallop
     * @param bannerClearance nobody has to lower the banner
     */
    public record Edge(int from, int to, Layer layer, int width, int headroom, boolean mountable, boolean bannerClearance, double cost) {
    }

    /** Who wants to go there. */
    public enum Traveller implements Predicate<Edge> {
        ON_FOOT {
            @Override
            public boolean test(Edge e) {
                return e.width >= 1 && e.headroom >= 2;
            }
        },
        MOUNTED {
            @Override
            public boolean test(Edge e) {
                return e.mountable && e.width >= 3 && e.headroom >= 5;
            }
        },
        WITH_BANNER {
            @Override
            public boolean test(Edge e) {
                return e.bannerClearance && e.headroom >= 6;
            }
        }
    }

    public record Route(List<Node> nodes, List<Edge> edges, double length) {
    }

    /** A step up or down counts for more than a step ahead. */
    private static final double CLIMB = 1.5;

    private final List<Node> nodes;
    private final List<Edge> edges;
    private final Map<String, Node> byName = new HashMap<>();
    /** Edges that leave a node are those from first[node] to first[node + 1]. */
    private final int[] first;
    private final Edge[] leaving;

    private RouteGraph(List<Node> nodes, List<Edge> edges) {
        this.nodes = List.copyOf(nodes);
        this.edges = List.copyOf(edges);
        nodes.forEach(n -> byName.put(n.name, n));
        first = new int[nodes.size() + 1];
        edges.forEach(e -> first[e.from + 1]++);
        for (int i = 0; i < nodes.size(); i++) {
            first[i + 1] += first[i];
        }
        leaving = new Edge[edges.size()];
        int[] next = first.clone();
        edges.forEach(e -> leaving[next[e.from]++] = e);
    }

    public List<Node> nodes() {
        return nodes;
    }

    public List<Edge> edges() {
        return edges;
    }

    public Node node(int id) {
        return nodes.get(id);
    }

    /** Null if there is none of that name. */
    public Node node(String name) {
        return byName.get(name);
    }

    public List<Node> on(Layer layer) {
        return nodes.stream().filter(n -> n.layer == layer).toList();
    }

    /**
     * The node somebody at this place is closest to. Another floor is never close: a block of height counts as much as
     * four blocks to the side.
     *
     * @return null if there are no nodes at all
     */
    public Node nearest(double x, double y, double z) {
        return nearest(x, y, z, n -> true);
    }

    public Node nearest(double x, double y, double z, Predicate<Node> which) {
        Node best = null;
        double least = Double.MAX_VALUE;
        for (Node n : nodes) {
            double dy = 4.0 * (n.y - y);
            double d = (n.x - x) * (n.x - x) + dy * dy + (n.z - z) * (n.z - z);
            if (d < least && which.test(n)) {
                least = d;
                best = n;
            }
        }
        return best;
    }

    /** Shortest way for that traveller, or null if there is none. */
    public Route route(Node from, Node to, Predicate<Edge> traveller) {
        int n = nodes.size();
        double[] cost = new double[n];
        Edge[] by = new Edge[n];
        boolean[] closed = new boolean[n];
        Arrays.fill(cost, Double.MAX_VALUE);
        Heap open = new Heap(Math.max(16, edges.size()));
        cost[from.id] = 0.0;
        open.add(from.id, 0.0);
        while (!open.isEmpty()) {
            int at = open.take();
            if (at == to.id) {
                return trace(from, to, by, cost[to.id]);
            }
            if (closed[at]) {
                continue;
            }
            closed[at] = true;
            for (int i = first[at]; i < first[at + 1]; i++) {
                Edge e = leaving[i];
                double c = cost[at] + e.cost;
                if (c < cost[e.to] && traveller.test(e)) {
                    cost[e.to] = c;
                    by[e.to] = e;
                    Node there = nodes.get(e.to);
                    open.add(e.to, c + there.distance(to.x, to.y, to.z));
                }
            }
        }
        return null;
    }

    private Route trace(Node from, Node to, Edge[] by, double length) {
        List<Node> way = new ArrayList<>();
        List<Edge> ways = new ArrayList<>();
        for (Node n = to; n != from; n = nodes.get(by[n.id].from)) {
            way.add(n);
            ways.add(by[n.id]);
        }
        way.add(from);
        Collections.reverse(way);
        Collections.reverse(ways);
        return new Route(List.copyOf(way), List.copyOf(ways), length);
    }

    /** Smallest first; the same node may be in it more than once. */
    private static final class Heap {
        private int[] what;
        private double[] key;
        private int size;

        Heap(int room) {
            what = new int[room];
            key = new double[room];
        }

        boolean isEmpty() {
            return size == 0;
        }

        void add(int w, double k) {
            if (size == what.length) {
                what = Arrays.copyOf(what, 2 * size);
                key = Arrays.copyOf(key, 2 * size);
            }
            int i = size++;
            while (i > 0 && key[i - 1 >> 1] > k) {
                what[i] = what[i - 1 >> 1];
                key[i] = key[i - 1 >> 1];
                i = i - 1 >> 1;
            }
            what[i] = w;
            key[i] = k;
        }

        int take() {
            int top = what[0];
            int w = what[--size];
            double k = key[size];
            int i = 0;
            while (2 * i + 1 < size) {
                int child = 2 * i + 1;
                if (child + 1 < size && key[child + 1] < key[child]) {
                    child++;
                }
                if (key[child] >= k) {
                    break;
                }
                what[i] = what[child];
                key[i] = key[child];
                i = child;
            }
            what[i] = w;
            key[i] = k;
            return top;
        }
    }

    // ---- Drawn up -------------------------------------------------------------------------------------

    public static final class Builder {
        private final List<Node> nodes = new ArrayList<>();
        private final List<Edge> edges = new ArrayList<>();
        private final Map<String, Node> byName = new HashMap<>();

        public Node node(String name, int x, int y, int z, Layer layer) {
            Node n = new Node(nodes.size(), name, x, y, z, layer);
            if (byName.put(name, n) != null) {
                throw new IllegalArgumentException("two places called " + name);
            }
            nodes.add(n);
            return n;
        }

        private Node known(String name) {
            Node n = byName.get(name);
            if (n == null) {
                throw new IllegalArgumentException("no place called " + name);
            }
            return n;
        }

        /** Both ways. */
        public Builder join(String a, String b, Layer layer, int width, int headroom, boolean mountable) {
            return oneWay(a, b, layer, width, headroom, mountable).oneWay(b, a, layer, width, headroom, mountable);
        }

        public Builder oneWay(String a, String b, Layer layer, int width, int headroom, boolean mountable) {
            Node from = known(a);
            Node to = known(b);
            double cost = from.distance(to.x, to.y, to.z) + (CLIMB - 1.0) * Math.abs(from.y - to.y);
            edges.add(new Edge(from.id, to.id, layer, width, headroom, mountable, headroom >= 6, cost));
            return this;
        }

        public RouteGraph build() {
            return new RouteGraph(nodes, edges);
        }
    }
}
