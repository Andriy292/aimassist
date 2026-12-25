package com.example.sder;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;

import java.util.*;

/** A* по блокам: ходьба, ступеньки, спуск, прокоп. Лаву и воду обходит. */
public class Route {
    private record Node(BlockPos pos, Node from, double g, double f) { }

    private final PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::f));
    private final HashMap<BlockPos, Double> cost = new HashMap<>();
    private final BlockPos start, goal;
    private Node best;
    private int expanded = 0;
    public List<BlockPos> result;

    public Route(BlockPos start, BlockPos goal) {
        this.start = start;
        this.goal = goal;
        best = new Node(start, null, 0, 0);
        open.add(best);
        cost.put(start, 0.0);
    }

    private double h(BlockPos p) { return p.getManhattanDistance(goal); }

    public void step(ClientWorld w) {
        for (int k = 0; k < 250 && result == null; k++) {
            Node n = open.poll();
            if (n == null || expanded++ > 8000) { finish(best); return; }
            double ex = n.pos.getX() - goal.getX(), ey = n.pos.getY() + 1.62 - goal.getY() - 0.5, ez = n.pos.getZ() - goal.getZ();
            if (ex * ex + ey * ey + ez * ez <= 10.0) { finish(n); return; }
            if (h(n.pos) < h(best.pos)) best = n;
            for (int d = 0; d < 4; d++) {
                int dx = d == 0 ? 1 : d == 1 ? -1 : 0, dz = d == 2 ? 1 : d == 3 ? -1 : 0;
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos to = n.pos.add(dx, dy, dz);
                    if (!floor(w, to.down())) continue;
                    double c = 1 + Math.abs(dy) * 0.5;
                    for (int u = 0; u <= (dy < 0 ? 2 : 1); u++) c += breakCost(w, to.up(u));
                    if (dy > 0) c += breakCost(w, n.pos.up(2));
                    if (c >= 1000) continue;
                    double g = n.g + c;
                    Double old = cost.get(to);
                    if (old != null && old <= g) continue;
                    cost.put(to, g);
                    open.add(new Node(to, n, g, g + h(to) * 1.2));
                }
            }
        }
    }

    private void finish(Node n) {
        result = new ArrayList<>();
        for (; n != null && !n.pos.equals(start); n = n.from) result.add(n.pos);
        Collections.reverse(result);
    }

    public static boolean liquid(ClientWorld w, BlockPos p) { return !w.getBlockState(p).getFluidState().isEmpty(); }

    public static boolean passable(ClientWorld w, BlockPos p) { return w.getBlockState(p).getCollisionShape(w, p).isEmpty(); }

    private static boolean floor(ClientWorld w, BlockPos p) {
        BlockState s = w.getBlockState(p);
        return !s.getCollisionShape(w, p).isEmpty() && s.getFluidState().isEmpty() && !s.isOf(Blocks.MAGMA_BLOCK);
    }

    private static double breakCost(ClientWorld w, BlockPos p) {
        if (liquid(w, p)) return 1000;
        if (passable(w, p)) return 0;
        if (w.getBlockState(p).getHardness(w, p) < 0 || w.getBlockEntity(p) != null) return 1000;
        if (liquid(w, p.up()) || liquid(w, p.north()) || liquid(w, p.south()) || liquid(w, p.east()) || liquid(w, p.west())) return 1000;
        return 3;
    }
}
