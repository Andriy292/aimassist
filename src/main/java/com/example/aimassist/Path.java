package com.example.aimassist;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

import java.util.*;

/** Маленький A* по блокам: ходьба, ступеньки, падение, прокоп. Лаву и воду обходит. */
public class Path {
    private static class Node {
        BlockPos pos; Node from; double g, f;
        Node(BlockPos p, Node from, double g, double f) { pos = p; this.from = from; this.g = g; this.f = f; }
    }

    private final PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(n -> n.f));
    private final HashMap<BlockPos, Double> cost = new HashMap<>();
    private final BlockPos start, goal;
    private Node best;
    private int expanded = 0;
    /** null, пока поиск не окончен. */
    public List<BlockPos> result;

    public Path(BlockPos start, BlockPos goal) {
        this.start = start;
        this.goal = goal;
        best = new Node(start, null, 0, h(start));
        open.add(best);
        cost.put(start, 0.0);
    }

    private double h(BlockPos p) {
        return Math.abs(p.getX() - goal.getX()) + Math.abs(p.getZ() - goal.getZ()) + Math.abs(p.getY() - goal.getY());
    }

    /** Руда достаётся рукой из этой точки. */
    private boolean reached(BlockPos p) {
        double dx = p.getX() - goal.getX(), dy = p.getY() + 1.62 - goal.getY() - 0.5, dz = p.getZ() - goal.getZ();
        return dx * dx + dy * dy + dz * dz <= 10.0;
    }

    /** Понемногу каждый тик, чтобы не лагало. */
    public void step(MinecraftClient mc) {
        for (int k = 0; k < 250 && result == null; k++) {
            Node n = open.poll();
            if (n == null || expanded++ > 8000) { finish(best); return; }
            if (reached(n.pos)) { finish(n); return; }
            if (h(n.pos) < h(best.pos)) best = n;
            for (int d = 0; d < 4; d++) {
                int dx = d == 0 ? 1 : d == 1 ? -1 : 0, dz = d == 2 ? 1 : d == 3 ? -1 : 0;
                for (int dy = -1; dy <= 1; dy++) add(mc, n, n.pos.add(dx, dy, dz), dy);
                // спрыгнуть на 2-3 блока по воздуху
                for (int drop = 2; drop <= 3; drop++) {
                    BlockPos to = n.pos.add(dx, -drop, dz);
                    boolean air = true;
                    for (int u = 0; u <= drop + 1; u++) air &= passable(mc, to.up(u)) && !liquid(mc, to.up(u));
                    if (air && floor(mc, to.down())) push(n, to, 1 + drop);
                }
            }
        }
    }

    private void add(MinecraftClient mc, Node n, BlockPos to, int dy) {
        if (!floor(mc, to.down())) return;
        double c = 1 + Math.abs(dy) * 0.5;
        int high = dy < 0 ? 2 : 1;
        for (int u = 0; u <= high; u++) c += breakCost(mc, to.up(u));
        if (dy > 0) c += breakCost(mc, n.pos.up(2));
        if (c < 1000) push(n, to, c);
    }

    private void push(Node n, BlockPos to, double step) {
        double g = n.g + step;
        Double old = cost.get(to);
        if (old != null && old <= g) return;
        cost.put(to, g);
        open.add(new Node(to, n, g, g + h(to) * 1.2));
    }

    private void finish(Node n) {
        result = new ArrayList<>();
        for (; n != null && !n.pos.equals(start); n = n.from) result.add(n.pos);
        Collections.reverse(result);
    }

    public static boolean liquid(MinecraftClient mc, BlockPos p) {
        return !mc.world.getBlockState(p).getFluidState().isEmpty();
    }

    public static boolean passable(MinecraftClient mc, BlockPos p) {
        return mc.world.getBlockState(p).getCollisionShape(mc.world, p).isEmpty();
    }

    private static boolean floor(MinecraftClient mc, BlockPos p) {
        BlockState s = mc.world.getBlockState(p);
        return !s.getCollisionShape(mc.world, p).isEmpty() && s.getFluidState().isEmpty()
                && s.getBlock() != net.minecraft.block.Blocks.MAGMA_BLOCK;
    }

    /** 0 = свободно, 3 = придётся копать, 1000 = нельзя. */
    private static double breakCost(MinecraftClient mc, BlockPos p) {
        if (liquid(mc, p)) return 1000;
        if (passable(mc, p)) return 0;
        BlockState s = mc.world.getBlockState(p);
        if (s.getHardness(mc.world, p) < 0 || mc.world.getBlockEntity(p) != null) return 1000;
        // не вскрывать блок, за которым лава или вода
        if (liquid(mc, p.up()) || liquid(mc, p.north()) || liquid(mc, p.south())
                || liquid(mc, p.east()) || liquid(mc, p.west())) return 1000;
        return 3;
    }
}
