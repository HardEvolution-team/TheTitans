package com.electrifiedded.thetitans.util.perf;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * PERF — block drops from explosions and titans pooled per server tick.
 * <p>
 * A titan fight spawned ~25k EntityItems in 2 minutes (traced with -Dthetitans.itemtrace): every titan fireball
 * explosion dropped one item per lucky block, landed titan falling blocks dropped themselves, smashes dropped their
 * pooled stacks. The loose items then took 30-35% of the server tick. Inside a capture scope (explosion drops,
 * titan block drops) items are not spawned; they are merged per 16-block cell and item kind and spawned at the end
 * of the server tick as full stacks at the average drop position. Nothing is lost.
 */
public final class ExplosionDropPool {
    private static final ExplosionDropPool INSTANCE = new ExplosionDropPool();
    private static int depth;
    private static World scopeWorld;
    private static final Map<World, Map<Long, List<Entry>>> pending = new IdentityHashMap<>();
    private static boolean registered;

    private ExplosionDropPool() {}

    public static void begin(World world) {
        if (world.isRemote) return;
        if (!registered) { registered = true; MinecraftForge.EVENT_BUS.register(INSTANCE); }
        if (depth++ == 0) scopeWorld = world;
    }

    public static void end(World world) {
        if (world.isRemote || depth == 0) return;
        if (--depth == 0) scopeWorld = null;
    }

    /** @return true when the item was taken into the pool (caller cancels the spawn). */
    public static boolean capture(World world, EntityItem item) {
        if (depth == 0 || world != scopeWorld) return false;
        add(world, item.posX, item.posY, item.posZ, item.getItem());
        return true;
    }

    /** Pooled drop for titan code paths that would otherwise spawn single items. */
    public static void drop(World world, double x, double y, double z, ItemStack stack) {
        if (world.isRemote) { return; }
        if (!registered) { registered = true; MinecraftForge.EVENT_BUS.register(INSTANCE); }
        add(world, x, y, z, stack);
    }

    private static void add(World world, double x, double y, double z, ItemStack s) {
        if (s.isEmpty()) return;
        s = s.copy();
        long cell = ((long)((int)Math.floor(x) >> 4) & 0x3FFFFFL) | (((long)((int)Math.floor(z) >> 4) & 0x3FFFFFL) << 22) | (((long)((int)Math.floor(y) >> 4) & 0xFFFFFL) << 44);
        List<Entry> list = pending.computeIfAbsent(world, w -> new HashMap<>()).computeIfAbsent(cell, c -> new ArrayList<>());
        for (Entry e : list) {
            if (e.stack.getCount() < e.stack.getMaxStackSize() && ItemStack.areItemsEqual(e.stack, s) && ItemStack.areItemStackTagsEqual(e.stack, s)) {
                int move = Math.min(s.getCount(), e.stack.getMaxStackSize() - e.stack.getCount());
                e.stack.grow(move);
                s.shrink(move);
                e.add(x, y, z, move);
                if (s.isEmpty()) return;
            }
        }
        Entry e = new Entry(s);
        e.add(x, y, z, s.getCount());
        list.add(e);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || pending.isEmpty()) return;
        depth = 0; scopeWorld = null;
        List<Map.Entry<World, Map<Long, List<Entry>>>> worlds = new ArrayList<>(pending.entrySet());
        pending.clear();
        for (Map.Entry<World, Map<Long, List<Entry>>> w : worlds) {
            World world = w.getKey();
            for (Map.Entry<Long, List<Entry>> cell : w.getValue().entrySet()) {
                List<EntityItem> near = null;
                for (Entry e : cell.getValue()) {
                    double x = e.x / e.w, y = e.y / e.w, z = e.z / e.w;
                    if (near == null) {
                        int cx = ((int)Math.floor(x) >> 4) << 4, cy = ((int)Math.floor(y) >> 4) << 4, cz = ((int)Math.floor(z) >> 4) << 4;
                        near = world.getEntitiesWithinAABB(EntityItem.class, new AxisAlignedBB(cx - 8, cy - 8, cz - 8, cx + 24, cy + 24, cz + 24));
                    }
                    // top up loose items already lying in this area before spawning new ones
                    for (EntityItem have : near) {
                        if (e.stack.isEmpty()) break;
                        ItemStack hs = have.getItem();
                        if (have.isDead || hs.getCount() >= hs.getMaxStackSize() || !ItemStack.areItemsEqual(hs, e.stack) || !ItemStack.areItemStackTagsEqual(hs, e.stack)) continue;
                        int move = Math.min(e.stack.getCount(), hs.getMaxStackSize() - hs.getCount());
                        ItemStack ns = hs.copy(); ns.grow(move); e.stack.shrink(move);
                        have.setItem(ns);
                    }
                    if (e.stack.isEmpty()) continue;
                    EntityItem it = new EntityItem(world, x, y, z, e.stack);
                    it.setDefaultPickupDelay();
                    world.spawnEntity(it);
                    near.add(it);
                }
            }
        }
    }

    private static final class Entry {
        final ItemStack stack;
        double x, y, z, w;
        Entry(ItemStack stack) { this.stack = stack; }
        void add(double px, double py, double pz, int n) { x += px * n; y += py * n; z += pz * n; w += n; }
    }
}
