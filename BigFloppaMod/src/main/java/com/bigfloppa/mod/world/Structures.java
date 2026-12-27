package com.bigfloppa.mod.world;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;

import com.bigfloppa.mod.FloppaMod;
import com.bigfloppa.mod.entity.*;

/**
 * Una estructura por celda de 96x96, siempre dentro de su celda (no se solapan). Cada chunk dibuja solo su parte,
 * asi no se cargan chunks vecinos.
 */
public class Structures {

    public static final int CELL = 96;
    public static final String[] NAMES = { "Templo", "Laboratorio", "Castillo", "Puesto", "Santuario" };
    private static final int[][] SIZE = { { 31, 37 }, { 29, 33 }, { 31, 33 }, { 25, 25 }, { 13, 13 } };
    private static final int[] TYPES = { 0, 1, 2, 3, 3, 4, 4, 4 };

    public static class Site {

        public int type, x, z, width, depth;

        public boolean contains(int bx, int bz, int margin) {
            return bx >= x - margin && bx < x + width + margin && bz >= z - margin && bz < z + depth + margin;
        }
    }

    public static Site site(long seed, int cellX, int cellZ) {
        Random r = new Random(seed ^ (cellX * 6298111L + cellZ * 91815541L));
        r.nextInt();
        Site s = new Site();
        s.type = TYPES[r.nextInt(TYPES.length)];
        s.width = SIZE[s.type][0];
        s.depth = SIZE[s.type][1];
        // los puestos pueden ser mas pequenos
        if (s.type == 3 && r.nextBoolean()) s.width = s.depth = 19;
        s.x = cellX * CELL + 12 + r.nextInt(CELL - 24 - s.width);
        s.z = cellZ * CELL + 12 + r.nextInt(CELL - 24 - s.depth);
        return s;
    }

    public static Site siteAt(long seed, int x, int z) {
        return site(seed, Math.floorDiv(x, CELL), Math.floorDiv(z, CELL));
    }

    // ---- lienzo recortado al chunk actual ----
    private final World world;
    private final Random random;
    private final int ox, oy, oz, minX, minZ;

    private Structures(World world, Site s, int y, int chunkX, int chunkZ) {
        this.world = world;
        this.random = new Random(world.getSeed() ^ (s.x * 31L + s.z) ^ (chunkX * 7919L + chunkZ));
        ox = s.x;
        oy = y;
        oz = s.z;
        minX = chunkX * 16;
        minZ = chunkZ * 16;
    }

    private boolean inside(int x, int z) {
        int wx = ox + x, wz = oz + z;
        return wx >= minX && wx < minX + 16 && wz >= minZ && wz < minZ + 16;
    }

    private void set(int x, int y, int z, Block block, int meta) {
        if (inside(x, z)) world.setBlock(ox + x, oy + y, oz + z, block, meta, 2);
    }

    private void set(int x, int y, int z, Block block) {
        set(x, y, z, block, 0);
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block block, int meta) {
        for (int x = x1; x <= x2; x++)
            for (int y = y1; y <= y2; y++)
                for (int z = z1; z <= z2; z++) set(x, y, z, block, meta);
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
        fill(x1, y1, z1, x2, y2, z2, block, 0);
    }

    private void walls(int x1, int y1, int z1, int x2, int y2, int z2, Block block, int meta) {
        fill(x1, y1, z1, x2, y2, z1, block, meta);
        fill(x1, y1, z2, x2, y2, z2, block, meta);
        fill(x1, y1, z1, x1, y2, z2, block, meta);
        fill(x2, y1, z1, x2, y2, z2, block, meta);
    }

    /** Anillo de escaleras inclinadas hacia el centro (tejados). */
    private void stairRing(int x1, int y, int z1, int x2, int z2, Block stairs) {
        fill(x1, y, z1, x2, y, z1, stairs, 2);
        fill(x1, y, z2, x2, y, z2, stairs, 3);
        fill(x1, y, z1 + 1, x1, y, z2 - 1, stairs, 0);
        fill(x2, y, z1 + 1, x2, y, z2 - 1, stairs, 1);
    }

    private void chest(int x, int y, int z) {
        if (!inside(x, z)) return;
        set(x, y, z, Blocks.chest);
        TileEntity te = world.getTileEntity(ox + x, oy + y, oz + z);
        if (!(te instanceof TileEntityChest)) return;
        Item[] loot = { Items.iron_ingot, Items.gold_ingot, Items.bread, Items.arrow, Items.cooked_fished, Items.cake,
                Items.golden_apple, Items.diamond, FloppaMod.fur };
        for (int i = 0; i < 5; i++) {
            Item item = loot[random.nextInt(loot.length)];
            int count = item == Items.cake || item == Items.golden_apple ? 1 : 1 + random.nextInt(3);
            ((TileEntityChest) te).setInventorySlotContents(random.nextInt(27), new ItemStack(item, count));
        }
    }

    private void spawn(net.minecraft.entity.EntityLiving mob, int x, int y, int z) {
        mob.setLocationAndAngles(ox + x + 0.5, oy + y, oz + z + 0.5, 180, 0);
        world.spawnEntityInWorld(mob);
    }

    private void soldier(int x, int y, int z, boolean bow) {
        if (!inside(x, z)) return;
        EntityFloppaMinecraft mob = new EntityFloppaMinecraft(world);
        mob.equip(bow);
        spawn(mob, x, y, z);
    }

    private void boss(EntityBrain mob, int x, int y, int z) {
        if (inside(x, z)) spawn(mob, x, y, z);
    }

    public static void generate(World world, Site s, int groundY, int chunkX, int chunkZ) {
        if (s.x + s.width <= chunkX * 16 || s.x >= chunkX * 16 + 16 || s.z + s.depth <= chunkZ * 16
                || s.z >= chunkZ * 16 + 16) return;
        Structures c = new Structures(world, s, groundY, chunkX, chunkZ);
        c.fill(0, 1, 0, s.width - 1, 18, s.depth - 1, Blocks.air);
        if (s.type == 0) c.temple();
        else if (s.type == 1) c.laboratory();
        else if (s.type == 2) c.castle();
        else if (s.type == 3) c.outpost(s.width);
        else c.shrine();
    }

    private void temple() {
        Block brick = Blocks.stonebrick;
        fill(0, 0, 0, 30, 0, 36, brick);
        fill(1, 1, 3, 29, 1, 36, brick);
        fill(11, 1, 2, 19, 1, 2, Blocks.stone_brick_stairs, 2);
        walls(2, 2, 5, 28, 11, 35, brick, 0);
        // entrada y columnas
        fill(12, 2, 5, 18, 7, 5, Blocks.air);
        for (int x = 4; x <= 26; x += 4) {
            fill(x, 2, 3, x, 9, 3, brick, 3);
            set(x, 10, 3, Blocks.stone_slab, 5);
        }
        // ventanas
        for (int z = 9; z <= 32; z += 4) {
            fill(2, 5, z, 2, 6, z, Blocks.iron_bars);
            fill(28, 5, z, 28, 6, z, Blocks.iron_bars);
        }
        // techo escalonado
        for (int i = 0; i < 4; i++) {
            fill(2 + i * 2, 12 + i, 5 + i * 2, 28 - i * 2, 12 + i, 35 - i * 2, brick);
            stairRing(1 + i * 2, 12 + i, 4 + i * 2, 29 - i * 2, 36 - i * 2, Blocks.stone_brick_stairs);
        }
        // salas laterales
        for (int x = 8; x <= 22; x += 14) {
            fill(x, 2, 6, x, 6, 13, brick);
            fill(x, 2, 9, x, 4, 10, Blocks.air);
        }
        fill(3, 2, 14, 27, 11, 14, brick);
        fill(12, 2, 14, 18, 7, 14, Blocks.air);
        fill(9, 16, 12, 21, 16, 28, Blocks.stone_slab, 5);
        // las salas laterales se dividen en dos cuartos
        for (int x = 3; x <= 23; x += 20) {
            fill(x, 2, 9, x + 4, 6, 10, brick);
            fill(x, 7, 6, x + 4, 7, 13, Blocks.stone_slab, 0);
        }
        for (int x = 8; x <= 22; x += 14) {
            fill(x, 2, 7, x, 3, 7, Blocks.air);
            fill(x, 2, 12, x, 3, 12, Blocks.air);
            fill(x, 2, 9, x, 4, 10, brick);
        }
        // corredores a los lados de la sala del jefe
        for (int x = 5; x <= 25; x += 20) {
            fill(x, 2, 15, x, 11, 34, brick);
            fill(x, 2, 18, x, 4, 19, Blocks.air);
            fill(x, 2, 30, x, 4, 31, Blocks.air);
            for (int z = 16; z <= 32; z += 8) set(x, 6, z, Blocks.glowstone);
        }
        fill(3, 2, 14, 4, 4, 14, Blocks.air);
        fill(26, 2, 14, 27, 4, 14, Blocks.air);
        fill(3, 2, 24, 4, 11, 24, brick);
        fill(3, 2, 24, 4, 3, 24, Blocks.air);
        fill(26, 2, 24, 27, 11, 24, brick);
        fill(26, 2, 24, 27, 3, 24, Blocks.air);
        chest(3, 2, 34);
        chest(27, 2, 34);
        // columnas de la sala del jefe y plataforma
        for (int z = 17; z <= 29; z += 6) {
            for (int x = 6; x <= 24; x += 18) {
                fill(x, 2, z, x, 11, z, brick, 3);
                set(x, 5, z, Blocks.glowstone);
            }
        }
        for (int x = 7; x <= 23; x += 8) {
            set(x, 11, 9, Blocks.glowstone);
            set(x, 11, 22, Blocks.glowstone);
            set(x, 11, 32, Blocks.glowstone);
        }
        // plataforma de energia donde Big Floppa se cura
        fill(8, 1, 18, 10, 1, 20, Blocks.gold_block);
        fill(9, 2, 31, 21, 2, 34, brick, 3);
        fill(12, 2, 30, 18, 2, 30, Blocks.stone_brick_stairs, 2);
        chest(3, 2, 6);
        chest(27, 2, 6);
        chest(15, 3, 34);
        // ruinas
        for (int i = 0; i < 60; i++) {
            int x = 2 + random.nextInt(27), z = 5 + random.nextInt(31);
            if (x == 2 || x == 28) set(x, 2 + random.nextInt(9), z, brick, 1 + random.nextInt(2));
        }
        soldier(5, 2, 8, false);
        soldier(25, 2, 8, true);
        boss(new EntityBigFloppa(world), 15, 2, 25);
    }

    private void laboratory() {
        Block brick = Blocks.stonebrick;
        fill(0, 0, 0, 28, 0, 32, brick);
        walls(1, 1, 1, 27, 8, 31, brick, 0);
        fill(1, 9, 1, 27, 9, 31, Blocks.stone_slab, 0);
        fill(13, 1, 1, 15, 3, 1, Blocks.air);
        for (int z = 4; z <= 28; z += 4) {
            fill(1, 3, z, 1, 4, z + 1, Blocks.glass_pane);
            fill(27, 3, z, 27, 4, z + 1, Blocks.glass_pane);
        }
        // recepcion, pasillo y salas de cristal
        fill(12, 1, 5, 16, 1, 5, Blocks.stone_slab, 8);
        fill(11, 1, 7, 11, 4, 14, brick);
        fill(17, 1, 7, 17, 4, 14, brick);
        fill(11, 2, 9, 11, 3, 12, Blocks.glass);
        fill(17, 2, 9, 17, 3, 12, Blocks.glass);
        fill(11, 1, 13, 11, 2, 13, Blocks.air);
        fill(17, 1, 13, 17, 2, 13, Blocks.air);
        for (int x = 4; x <= 22; x += 18) {
            for (int z = 8; z <= 12; z += 4) {
                set(x, 1, z, Blocks.stone_brick_stairs, 4);
                set(x + 1, 1, z, Blocks.stone_slab, 8);
                set(x + 2, 1, z, Blocks.stone_brick_stairs, 5);
                set(x + 1, 2, z, Blocks.brewing_stand);
            }
        }
        // pasillos estrechos y cuartos a ambos lados
        for (int x = 9; x <= 19; x += 10) {
            fill(x, 1, 2, x, 8, 14, brick);
            fill(x, 1, 4, x, 2, 4, Blocks.air);
            fill(x, 1, 12, x, 2, 12, Blocks.air);
            fill(x, 3, 7, x, 4, 9, Blocks.glass);
        }
        for (int x = 2; x <= 19; x += 17) {
            fill(x, 1, 10, x + 7, 8, 10, brick);
            fill(x + 3, 1, 10, x + 4, 2, 10, Blocks.air);
            set(x + 3, 9, 6, Blocks.glowstone);
        }
        fill(11, 1, 8, 11, 2, 8, Blocks.air);
        fill(17, 1, 8, 17, 2, 8, Blocks.air);
        chest(3, 1, 3);
        chest(25, 1, 3);
        // camara de contencion
        fill(2, 1, 15, 26, 8, 15, brick);
        fill(5, 2, 15, 9, 5, 15, Blocks.glass);
        fill(19, 2, 15, 23, 5, 15, Blocks.glass);
        fill(13, 1, 15, 15, 3, 15, Blocks.air);
        for (int x = 5; x <= 23; x += 6) {
            set(x, 9, 5, Blocks.glowstone);
            set(x, 9, 12, Blocks.glowstone);
            set(x, 9, 20, Blocks.glowstone);
            set(x, 9, 27, Blocks.glowstone);
        }
        // dispositivo de energia con el que Floppa Cube se cura
        set(22, 1, 23, FloppaMod.energyDevice);
        soldier(6, 1, 5, false);
        soldier(22, 1, 5, true);
        boss(new EntityFloppaCube(world), 14, 1, 23);
    }

    private void castle() {
        Block wool = Blocks.wool;
        fill(0, 0, 0, 30, 0, 32, Blocks.quartz_block);
        walls(2, 1, 2, 28, 9, 30, wool, 6);
        walls(2, 3, 2, 28, 3, 30, Blocks.quartz_block, 0);
        walls(2, 7, 2, 28, 7, 30, wool, 3);
        for (int x = 2; x <= 28; x += 2) {
            set(x, 10, 2, wool, 4);
            set(x, 10, 30, wool, 4);
        }
        for (int z = 2; z <= 30; z += 2) {
            set(2, 10, z, wool, 4);
            set(28, 10, z, wool, 4);
        }
        int[][] towers = { { 0, 0 }, { 26, 0 }, { 0, 28 }, { 26, 28 } };
        int colour = 1;
        for (int[] t : towers) {
            walls(t[0], 1, t[1], t[0] + 4, 12, t[1] + 4, wool, colour);
            for (int i = 0; i < 3; i++) fill(t[0] + i, 13 + i, t[1] + i, t[0] + 4 - i, 13 + i, t[1] + 4 - i, wool, 14);
            set(t[0] + 2, 16, t[1] + 2, Blocks.glowstone);
            colour += 3;
        }
        fill(12, 1, 2, 18, 5, 2, Blocks.air);
        for (int z = 6; z <= 26; z += 5) {
            fill(2, 4, z, 2, 5, z + 1, Blocks.glass_pane);
            fill(28, 4, z, 28, 5, z + 1, Blocks.glass_pane);
        }
        fill(3, 1, 10, 27, 9, 10, wool, 2);
        fill(12, 1, 10, 18, 5, 10, Blocks.air);
        fill(13, 0, 3, 17, 0, 28, wool, 14);
        // base de piedra, escalones de entrada y alas con pasillo y cuartos
        walls(2, 1, 2, 28, 1, 30, Blocks.stonebrick, 0);
        fill(12, 1, 2, 18, 1, 2, Blocks.air);
        fill(12, 0, 1, 18, 0, 1, Blocks.stone, 0);
        fill(12, 1, 1, 18, 1, 1, Blocks.stone_slab, 0);
        for (int x = 6; x <= 23; x += 17) {
            fill(x, 1, 10, x + 1, 3, 10, Blocks.air);
        }
        for (int side = 0; side < 2; side++) {
            int roomX = side == 0 ? 3 : 26;
            int inner = side == 0 ? 5 : 25;
            int outer = side == 0 ? 8 : 22;
            int floorX = side == 0 ? 3 : 22;
            fill(floorX, 0, 11, floorX + 5, 0, 29, Blocks.stone);
            fill(floorX, 6, 11, floorX + 5, 6, 29, Blocks.stone_slab);
            fill(inner, 1, 11, inner, 5, 29, Blocks.quartz_block);
            fill(outer, 1, 11, outer, 6, 29, wool, side == 0 ? 2 : 9);
            for (int z = 17; z <= 23; z += 6) fill(roomX, 1, z, roomX + 1, 5, z, wool, 1);
            for (int z = 14; z <= 26; z += 6) {
                fill(inner, 1, z, inner, 2, z, Blocks.air);
                set(roomX, 1, z, Blocks.fence);
                set(roomX, 2, z, Blocks.carpet, 4);
                set(roomX, 6, z, Blocks.glowstone);
            }
            for (int z = 14; z <= 20; z += 6) fill(outer, 1, z, outer, 3, z, Blocks.air);
        }
        // mesas
        for (int x = 5; x <= 25; x += 4) {
            set(x, 1, 7, Blocks.fence);
            set(x, 2, 7, Blocks.cake);
        }
        // plataforma de cumpleanos
        fill(9, 1, 25, 21, 1, 29, Blocks.quartz_block);
        fill(12, 1, 24, 18, 1, 24, Blocks.quartz_stairs, 2);
        for (int x = 10; x <= 20; x += 2) set(x, 2, 29, Blocks.cake);
        for (int x = 3; x <= 27; x++) set(x, 8, 29, wool, x % 6);
        for (int x = 6; x <= 24; x += 6) {
            for (int z = 6; z <= 24; z += 6) set(x, 0, z, Blocks.glowstone);
            fill(x, 9, 20, x, 9, 20, Blocks.glowstone);
        }
        set(5, 5, 29, Blocks.glowstone);
        set(25, 5, 29, Blocks.glowstone);
        chest(3, 1, 3);
        chest(27, 1, 3);
        chest(3, 1, 28);
        soldier(7, 1, 5, false);
        soldier(23, 1, 5, true);
        boss(new EntityMuffinCat(world), 15, 1, 19);
    }

    private void outpost(int size) {
        Block brick = Blocks.stonebrick;
        int m = size - 1, mid = size / 2;
        fill(0, 0, 0, m, 0, m, brick);
        walls(1, 1, 1, m - 1, 4, m - 1, brick, 0);
        // adarve y almenas
        for (int i = 2; i <= m - 2; i++) {
            set(i, 4, 2, Blocks.planks);
            set(i, 4, m - 2, Blocks.planks);
            set(2, 4, i, Blocks.planks);
            set(m - 2, 4, i, Blocks.planks);
        }
        walls(1, 5, 1, m - 1, 5, m - 1, Blocks.fence, 0);
        fill(mid - 1, 1, 1, mid + 1, 3, 1, Blocks.air);
        for (int i = 6; i <= m - 6; i += 4) {
            set(i, 2, 1, Blocks.air);
            set(1, 2, i, Blocks.air);
            set(m - 1, 2, i, Blocks.air);
        }
        // torres
        for (int tx = 0; tx <= m - 3; tx += m - 3) {
            for (int tz = 0; tz <= m - 3; tz += m - 3) {
                walls(tx, 1, tz, tx + 3, 7, tz + 3, brick, 0);
                fill(tx, 4, tz, tx + 3, 4, tz + 3, Blocks.planks);
                walls(tx, 6, tz, tx + 3, 6, tz + 3, Blocks.iron_bars, 0);
                fill(tx, 8, tz, tx + 3, 8, tz + 3, Blocks.stone_slab, 5);
                int door = tz == 0 ? tz + 3 : tz;
                fill(tx + 1, 5, door, tx + 2, 6, door, Blocks.air);
                fill(tx + 1, 1, door, tx + 2, 2, door, Blocks.air);
            }
        }
        // escaleras al adarve (suben hacia +z)
        for (int i = 0; i < 4; i++) {
            set(3, 1 + i, 6 + i, Blocks.stone_brick_stairs, 2);
            set(m - 3, 1 + i, 6 + i, Blocks.stone_brick_stairs, 2);
            if (i > 0) {
                fill(3, 1, 6 + i, 3, i, 6 + i, brick);
                fill(m - 3, 1, 6 + i, m - 3, i, 6 + i, brick);
            }
        }
        // cuartos al fondo
        walls(5, 1, m - 6, m - 5, 3, m - 2, Blocks.planks, 0);
        fill(5, 4, m - 6, m - 5, 4, m - 2, Blocks.stone_slab, 0);
        fill(mid, 1, m - 6, mid, 3, m - 2, Blocks.planks);
        fill(mid - 2, 1, m - 6, mid - 2, 2, m - 6, Blocks.air);
        fill(mid + 2, 1, m - 6, mid + 2, 2, m - 6, Blocks.air);
        chest(6, 1, m - 3);
        chest(m - 6, 1, m - 3);
        set(mid, 0, mid - 2, Blocks.glowstone);
        soldier(mid - 3, 1, mid - 3, false);
        soldier(mid + 3, 1, mid - 3, false);
        soldier(mid, 1, mid - 1, false);
        soldier(2, 5, mid, true);
        soldier(m - 2, 5, mid, true);
        if (size > 20) {
            soldier(mid, 5, 2, true);
            soldier(mid, 1, 6, false);
        }
    }

    private void shrine() {
        Block brick = Blocks.stonebrick;
        for (int x = 0; x < 13; x++)
            for (int z = 0; z < 13; z++) set(x, 0, z, brick, random.nextInt(3));
        for (int x = 1; x <= 11; x += 5) {
            for (int z = 1; z <= 11; z += 5) {
                if (x == 6 && z == 6) continue;
                fill(x, 1, z, x, 1 + random.nextInt(5), z, brick, random.nextInt(3));
            }
        }
        // camara interior
        walls(4, 1, 4, 8, 3, 8, brick, 2);
        fill(4, 4, 4, 8, 4, 8, Blocks.stone_slab, 5);
        fill(6, 1, 4, 6, 2, 4, Blocks.air);
        fill(5, 1, 2, 7, 1, 2, Blocks.stone_brick_stairs, 2);
        set(6, 1, 2, Blocks.air);
        set(random.nextBoolean() ? 5 : 7, 1, 7, Blocks.web);
        set(6, 0, 6, Blocks.glowstone);
        chest(6, 1, 7);
        // cofre escondido bajo el suelo
        fill(2, -2, 9, 2, -1, 9, Blocks.air);
        chest(2, -2, 9);
    }
}
