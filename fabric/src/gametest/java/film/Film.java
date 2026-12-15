package film;

import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.DoubleFunction;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.impl.client.gametest.context.TestSingleplayerContextImpl;
import net.fabricmc.fabric.impl.client.gametest.util.ClientGameTestImpl;
import net.fabricmc.fabric.impl.client.gametest.world.TestWorldSaveImpl;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Films the showcase video in the Christmas Village map, one scene per run (FILM picks it).
 * Frames are drawn one at a time at exact points in game time, so the result is a smooth 60 fps
 * clip however slowly the machine renders.
 */
public final class Film implements FabricClientGameTest {
    public static final int W = 1920, H = 1080;
    ClientGameTestContext ctx;
    TestSingleplayerContext world;
    Path out;
    private final Rec rec = new Rec();

    @Override
    public void runTest(ClientGameTestContext context) {
        ctx = context;
        String job = System.getenv().getOrDefault("FILM", "scout");
        out = Path.of(System.getenv().getOrDefault("FILM_OUT", "film")).toAbsolutePath();
        ctx.runOnClient(mc -> {
            var o = mc.options;
            o.bobView().set(false);
            o.pauseOnLostFocus = false;
            o.framerateLimit().set(260);
            o.enableVsync().set(false);
            o.renderDistance().set(12);
            o.simulationDistance().set(8);
            o.entityDistanceScaling().set(5.0);
            o.guiScale().set(4);
            o.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
        });
        ctx.getInput().resizeWindow(W, H);
        open("village");
        hud(false);
        for (String c : List.of("gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false",
                "gamerule random_tick_speed 0", "gamerule mob_griefing false", "gamerule show_death_messages false",
                "gamerule send_command_feedback false", "gamerule show_advancement_messages false", "weather clear", "time set 1500",
                "kill @e[type=!player]")) cmd(c);
        try {
            if (job.startsWith("scout")) scout(System.getenv().getOrDefault("FILM_SPOTS", ""));
            else new Scenes(this).run(job);
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            Rec.skipLoop = false;
            Rec.clock = false;
            Cam.now = null;
        }
        world.close();
    }

    // ------------------------------------------------------------------ world

    /** Opens a save from the saves folder, clicking through the "old world" questions. */
    private void open(String name) {
        Path dir = FabricLoader.getInstance().getGameDir().resolve("saves").resolve(name);
        ctx.runOnClient(mc -> mc.createWorldOpenFlows().openWorld(name, () -> {
            throw new AssertionError("World opening was cancelled");
        }));
        for (int i = 0; i < 20 * 600; i++) {
            ctx.waitTick();
            String clicked = ctx.computeOnClient(mc -> {
                if (mc.level != null || mc.gui.screen() == null) return null;
                for (var child : mc.gui.screen().children()) {
                    if (child instanceof AbstractWidget w && w.active && w.visible) {
                        String text = w.getMessage().getString();
                        if (text.matches("(?i).*(know what i'm doing|load anyway|^yes$|proceed|continue).*")) {
                            double s = mc.getWindow().getGuiScale();
                            return text + "|" + (w.getX() + w.getWidth() / 2.0) * s + "|" + (w.getY() + w.getHeight() / 2.0) * s;
                        }
                    }
                }
                return null;
            });
            if (clicked != null) {
                String[] p = clicked.split("\\|");
                System.out.println("FILM clicking '" + p[0] + "'");
                ctx.getInput().setCursorPos(Double.parseDouble(p[1]), Double.parseDouble(p[2]));
                ctx.waitTick();
                ctx.getInput().pressMouse(0);
                ctx.waitTicks(10);
            }
            if (i % 100 == 0) {
                System.out.println("FILM opening, screen " + ctx.computeOnClient(mc -> mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getName()));
            }
            if (ctx.computeOnClient(mc -> mc.level != null && mc.player != null)) break;
        }
        ClientGameTestImpl.waitForWorldLoad(ctx);
        var server = ctx.computeOnClient(Minecraft::getSingleplayerServer);
        world = new TestSingleplayerContextImpl(ctx, new TestWorldSaveImpl(ctx, dir), server);
        System.out.println("FILM world open");
    }

    void cmd(String c) {
        world.getServer().runCommand(c);
    }

    /** Runs a command as the player, at the player. */
    void me(String c) {
        cmd("execute as @a at @s run " + c);
    }

    static String n(double v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }

    /** The y a player stands at on this column (on top of snow layers, leaves count as ground). */
    double ground(double x, double z) {
        return world.getServer().computeOnServer(s -> {
            ServerLevel level = s.overworld();
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
            var below = new BlockPos(bx, y - 1, bz);
            var shape = level.getBlockState(below).getCollisionShape(level, below);
            return shape.isEmpty() ? (double) y : below.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
        });
    }

    void waitChunks() {
        int last = -1, quiet = 0;
        for (int i = 0; i < 600 && quiet < 4; i++) {
            ctx.waitTicks(10);
            int now = ctx.computeOnClient(mc -> mc.level.getChunkSource().getLoadedChunksCount()
                    + (mc.levelRenderer.hasRenderedAllSections() ? 0 : 100000 + (int) (System.nanoTime() % 1000)));
            quiet = now == last ? quiet + 1 : 0;
            last = now;
        }
    }

    void hud(boolean on) {
        ctx.runOnClient(mc -> {
            if (mc.gui.hud.isHidden() == on) mc.gui.hud.toggle();
        });
    }

    /** Points the player's head (and so a first-person camera) without any interpolation wobble. */
    static void look(LocalPlayer p, float yaw, float pitch) {
        p.setYRot(yaw);
        p.yRotO = yaw;
        p.setXRot(pitch);
        p.xRotO = pitch;
        p.yHeadRot = yaw;
        p.yHeadRotO = yaw;
        p.yBodyRot = yaw;
        p.yBodyRotO = yaw;
    }

    // ------------------------------------------------------------------ filming

    /** One continuous camera take. */
    static final class Shot {
        final String name;
        final double seconds;
        final TreeMap<Integer, List<Runnable>> events = new TreeMap<>();
        BiConsumer<Minecraft, Double> frame = (mc, t) -> { };
        DoubleFunction<double[]> cursor;
        final List<Double> clicks = new ArrayList<>();
        int warm = 24;

        Shot(String name, double seconds) {
            this.name = name;
            this.seconds = seconds;
        }

        /** Runs on the test thread just before the tick that starts at {@code sec}. */
        Shot at(double sec, Runnable r) {
            events.computeIfAbsent((int) Math.round(sec * 20), k -> new ArrayList<>()).add(r);
            return this;
        }

        /** Runs on the client thread before every frame, with the clip time in seconds. */
        Shot each(BiConsumer<Minecraft, Double> f) {
            frame = f;
            return this;
        }

        /** The mouse in window pixels at clip time t, or null when hidden. */
        Shot cursor(DoubleFunction<double[]> f) {
            cursor = f;
            return this;
        }
    }

    void film(Shot s) throws Exception {
        Path file = out.resolve(s.name + ".mp4");
        int ticks = (int) Math.ceil(s.seconds * 20);
        Rec.clock = true;
        // Settle: chunks, shader history (TAA) and lighting, on the opening frame.
        for (int i = 0; i < s.warm; i++) {
            if (s.cursor != null) {
                double[] c = s.cursor.apply(0);
                ctx.getInput().setCursorPos(c[0], c[1]);
            }
            if (i % 3 == 0) ctx.waitTick();
            ctx.computeOnClient(mc -> {
                s.frame.accept(mc, 0.0);
                return Rec.draw(mc, 0);
            });
            Rec.skipLoop = true;
        }
        // The events at tick 0 run before the clip starts, so the first frame already shows them.
        rec.start(file, W, H);
        long index = 0;
        long started = System.nanoTime();
        for (int tick = 0; tick < ticks; tick++) {
            for (Runnable r : s.events.getOrDefault(tick, List.of())) r.run();
            ctx.waitTick();
            for (int sub = 0; sub < Rec.SUB; sub++) {
                double t = (tick * Rec.SUB + sub) / (double) Rec.FPS;
                float partial = sub / (float) Rec.SUB;
                double[] c = s.cursor == null ? null : s.cursor.apply(t);
                if (c != null) ctx.getInput().setCursorPos(c[0], c[1]);
                ByteBuffer px = ctx.computeOnClient(mc -> {
                    s.frame.accept(mc, t);
                    return Rec.draw(mc, partial);
                });
                boolean click = false;
                for (double ct : s.clicks) if (t >= ct && t < ct + 0.12) click = true;
                rec.note(c == null ? 0 : c[0], c == null ? 0 : c[1], c != null, click);
                rec.write(px, index++);
            }
            if (tick % 20 == 0) {
                System.out.printf(Locale.ROOT, "FILM %s %d/%d ticks, %.1f s a frame%n", s.name, tick, ticks,
                        (System.nanoTime() - started) / 1e9 / Math.max(1, index));
            }
        }
        rec.finish();
        Rec.skipLoop = false;
        System.out.println("FILM wrote " + file + " (" + index + " frames)");
    }

    // ------------------------------------------------------------------ scouting

    /** Stills to pick spots from. Spots: "name x z yaw pitch up time fov weather; ..." */
    private void scout(String spots) throws Exception {
        cmd("gamemode spectator @a");
        for (String spec : spots.split(";")) {
            spec = spec.trim();
            if (spec.isEmpty()) continue;
            String[] a = spec.split("\\s+");
            String name = a[0];
            double x = Double.parseDouble(a[1]), z = Double.parseDouble(a[2]);
            float yaw = Float.parseFloat(a[3]), pitch = Float.parseFloat(a[4]);
            double up = Double.parseDouble(a[5]);
            cmd("time set " + a[6]);
            cmd("weather " + (a.length > 8 ? a[8] : "clear"));
            float fov = a.length > 7 ? Float.parseFloat(a[7]) : 70;
            double y = ground(x, z) + up;
            cmd("tp @a " + n(x) + " " + n(y) + " " + n(z) + " " + yaw + " " + pitch);
            Cam.now = new Cam(x, y, z, yaw, pitch, fov, false);
            ctx.waitTicks(20);
            waitChunks();
            Rec.clock = true;
            ByteBuffer px = null;
            for (int i = 0; i < 16; i++) {
                ctx.waitTick();
                px = ctx.computeOnClient(mc -> Rec.draw(mc, 0));
                Rec.skipLoop = true;
            }
            Rec.skipLoop = false;
            Rec.still(px, W, H, out.resolve("scout").resolve(name + ".png"), true);
            System.out.println("FILM still " + name + " at " + n(x) + " " + n(y) + " " + n(z));
        }
        Cam.now = null;
        Files.createDirectories(out);
    }
}
