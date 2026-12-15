package film;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

/** The scenes of the Christmas Presents showcase. Each FILM job films one or more of them. */
final class Scenes {
    private final Film f;

    Scenes(Film film) {
        f = film;
    }

    // ------------------------------------------------------------------ places (filled in from the scouting stills)

    /** A spot on the ground: x/z, and the yaw the viewer faces at it. */
    record Spot(double x, double z, float yaw) {
        double fx() { return -Math.sin(Math.toRadians(yaw)); }
        double fz() { return Math.cos(Math.toRadians(yaw)); }
        /** right/forward as the viewer sees it */
        double px(double right, double forward) { return x + fx() * forward - fz() * right; }
        double pz(double right, double forward) { return z + fz() * forward + fx() * right; }
    }

    static Spot DESIGN = spot("DESIGN", 470, 425, 90);
    static Spot TREE = spot("TREE", 505, 425, -90);
    static Spot OPEN = spot("OPEN", 470, 430, 90);
    static Spot PRANK = spot("PRANK", 470, 435, 90);

    /** FILM_SPOT_<NAME>="x z yaw" overrides a spot without a rebuild of the scene code. */
    static Spot spot(String name, double x, double z, float yaw) {
        String v = System.getenv("FILM_SPOT_" + name);
        if (v == null || v.isBlank()) return new Spot(x, z, yaw);
        String[] a = v.trim().split("\\s+");
        return new Spot(Double.parseDouble(a[0]), Double.parseDouble(a[1]), Float.parseFloat(a[2]));
    }

    void run(String job) throws Exception {
        String time = System.getenv().getOrDefault("FILM_TIME", "1500");
        f.cmd("time set " + time);
        f.cmd("weather " + System.getenv().getOrDefault("FILM_WEATHER", "clear"));
        for (String scene : job.split(",")) {
            f.viewDistance(scene.trim().equals("intro") || scene.trim().equals("outro") ? 12 : 7);
            switch (scene.trim()) {
                case "intro" -> intro();
                case "design" -> design();
                case "gallery" -> gallery();
                case "open" -> openFirstPerson();
                case "open3" -> openThirdPerson();
                case "notyours" -> notYours();
                case "lock" -> lock();
                case "naughty" -> naughty();
                case "outro" -> outro();
                default -> throw new IllegalArgumentException("Unknown scene " + scene);
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private static String n(double v) {
        return Film.n(v);
    }

    private int gy(double x, double z) {
        return (int) Math.floor(f.ground(x, z) + 0.01);
    }

    /** Clears snow layers and loose plants where a present goes, so it sits on the ground. */
    private int clearAt(int x, int z) {
        int y = gy(x + .5, z + .5);
        f.cmd("execute if block " + x + " " + y + " " + z + " #minecraft:replaceable run setblock " + x + " " + y + " " + z + " minecraft:air");
        return gy(x + .5, z + .5);
    }

    record Look(String shape, int paper, int ribbon, String pattern, String bow) { }

    static final Look CLASSIC = new Look("cube", 0xC62828, 0xF2C94C, "plain", "big_bow");
    static final Look[] LOOKS = {
            CLASSIC,
            new Look("tall", 0x2E7D32, 0xFAFAFA, "stripes", "rosette"),
            new Look("wide", 0x1E88E5, 0xFAFAFA, "stars", "bow"),
            new Look("small", 0xF2C94C, 0xC62828, "dots", "knot"),
            new Look("cube", 0xFAFAFA, 0xC62828, "stripes", "big_bow"),
            new Look("tall", 0x8E24AA, 0xF2C94C, "stars", "bow"),
            new Look("wide", 0xC62828, 0x2E7D32, "dots", "rosette"),
            new Look("small", 0x0D2B6B, 0xC0C7CF, "stars", "big_bow"),
    };

    /** Puts a wrapped present at x z (on the ground), facing the viewer at yaw. */
    private int[] present(double wx, double wz, float viewYaw, Look look, String to, String from, String lock, String naughty, String gifts) {
        int x = (int) Math.floor(wx), z = (int) Math.floor(wz);
        int y = clearAt(x, z);
        String facing = facing(viewYaw);
        long opensOn = -1;
        if (lock.equals("christmas_day")) {
            LocalDate today = LocalDate.now();
            LocalDate d = LocalDate.of(today.getYear(), 12, 25);
            if (d.isBefore(today)) d = d.plusYears(1);
            opensOn = d.toEpochDay();
        }
        f.cmd("setblock " + x + " " + y + " " + z + " christmaspresents:present[facing=" + facing + ",shape=" + look.shape() + "]{Paper:" + look.paper()
                + ",Ribbon:" + look.ribbon() + ",Pattern:\"" + look.pattern() + "\",Bow:\"" + look.bow() + "\",To:\"" + to + "\",From:\"" + from
                + "\",Wrapped:1b,Lock:\"" + lock + "\",OpensOn:" + opensOn + "L,Naughty:\"" + naughty + "\",Items:[" + gifts + "]} replace");
        return new int[] {x, y, z};
    }

    /** The block facing that shows its front (tag side) to someone looking along viewYaw. */
    private static String facing(float viewYaw) {
        int q = Math.floorMod(Math.round(viewYaw / 90f), 4);
        // Looking south (yaw 0) we see the north face, so the present faces north.
        return switch (q) { case 0 -> "north"; case 1 -> "east"; case 2 -> "south"; default -> "west"; };
    }

    private static String gifts(String... ids) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < ids.length; i++) {
            String[] p = ids[i].split("\\*");
            out.add("{Slot:" + i + "b,id:\"" + p[0] + "\",count:" + (p.length > 1 ? p[1] : "1") + "}");
        }
        return String.join(",", out);
    }

    /** Stands the player at a spot, facing the yaw, in survival with an empty hand. */
    private void stand(Spot s, double back, float pitch) {
        double x = s.px(0, -back), z = s.pz(0, -back);
        f.cmd("gamemode survival @a");
        f.cmd("clear @a");
        f.cmd("effect give @a minecraft:resistance infinite 255 true");
        f.cmd("tp @a " + n(x) + " " + n(f.ground(x, z)) + " " + n(z) + " " + s.yaw() + " " + pitch);
        f.ctx.waitTicks(10);
    }

    private static double clamp01(double v) {
        return Math.max(0, Math.min(1, v));
    }

    static double smooth(double v) {
        v = clamp01(v);
        return v * v * v * (v * (v * 6 - 15) + 10);
    }

    static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** Shortest-way angle blend. */
    static float lerpAngle(float a, float b, double t) {
        float d = ((b - a) % 360 + 540) % 360 - 180;
        return (float) (a + d * t);
    }

    /** A dolly between two camera poses with soft start and stop. */
    static Cam dolly(Cam a, Cam b, double t) {
        double e = smooth(t);
        return new Cam(lerp(a.x(), b.x(), e), lerp(a.y(), b.y(), e), lerp(a.z(), b.z(), e), lerpAngle(a.yaw(), b.yaw(), e),
                (float) lerp(a.pitch(), b.pitch(), e), (float) lerp(a.fov(), b.fov(), e), a.detached());
    }

    /** A camera circling (cx, cy, cz) at radius r, height h above it, angle in degrees (0 = south of it). */
    static Cam orbit(double cx, double cy, double cz, double r, double h, double angle, float fov) {
        double a = Math.toRadians(angle);
        double x = cx - Math.sin(a) * r, z = cz + Math.cos(a) * r;
        return Cam.look(x, cy + h, z, cx, cy, cz, fov);
    }

    /** Human mouse: minimum-jerk moves between waypoints {t, x, y} with a slight arc. */
    static final class Mouse {
        final List<double[]> pts = new ArrayList<>();

        Mouse at(double t, double x, double y) {
            pts.add(new double[] {t, x, y});
            return this;
        }

        double[] apply(double t) {
            if (pts.isEmpty()) return null;
            double[] prev = pts.getFirst();
            if (t <= prev[0]) return new double[] {prev[1], prev[2]};
            for (int i = 1; i < pts.size(); i++) {
                double[] p = pts.get(i);
                // each move takes up to 0.55 s and ends at its waypoint time
                double dur = Math.min(0.55, p[0] - prev[0]);
                double start = p[0] - dur;
                if (t < p[0]) {
                    if (t < start) return new double[] {prev[1], prev[2]};
                    double u = (t - start) / dur, e = smooth(u);
                    double dx = p[1] - prev[1], dy = p[2] - prev[2], len = Math.hypot(dx, dy);
                    double arc = Math.sin(Math.PI * e) * Math.min(40, len * 0.08);
                    double nx = len == 0 ? 0 : -dy / len, ny = len == 0 ? 0 : dx / len;
                    return new double[] {prev[1] + dx * e + nx * arc, prev[2] + dy * e + ny * arc};
                }
                prev = p;
            }
            return new double[] {prev[1], prev[2]};
        }
    }

    /** Window-pixel centre of a widget, picked by class simple name, message text or index among matches. */
    private double[] widget(String kind, String text, int index) {
        return f.ctx.computeOnClient(mc -> {
            double s = mc.getWindow().getGuiScale();
            int i = 0;
            for (var child : mc.gui.screen().children()) {
                if (!(child instanceof AbstractWidget w)) continue;
                boolean match = (kind == null || w.getClass().getSimpleName().equals(kind))
                        && (text == null || w.getMessage().getString().toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT)));
                if (match && i++ == index) {
                    return new double[] {(w.getX() + w.getWidth() / 2.0) * s, (w.getY() + w.getHeight() / 2.0) * s};
                }
            }
            throw new IllegalStateException("No widget " + kind + " " + text + " #" + index);
        });
    }

    /** Window-pixel centre of a menu slot. */
    private double[] slot(int index) {
        return f.ctx.computeOnClient(mc -> {
            var screen = (AbstractContainerScreen<?>) mc.gui.screen();
            Slot sl = screen.getMenu().slots.get(index);
            double s = mc.getWindow().getGuiScale();
            int left, top;
            try {
                var lf = AbstractContainerScreen.class.getDeclaredField("leftPos");
                var tf = AbstractContainerScreen.class.getDeclaredField("topPos");
                lf.setAccessible(true);
                tf.setAccessible(true);
                left = lf.getInt(screen);
                top = tf.getInt(screen);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            return new double[] {(left + sl.x + 8) * s, (top + sl.y + 8) * s};
        });
    }

    private void click() {
        f.ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
    }

    private void use() {
        f.ctx.getInput().pressKey(o -> o.keyUse);
    }

    // ------------------------------------------------------------------ scenes

    /** Aerial: a slow glide over the village toward the presents under the big tree. */
    private void intro() throws Exception {
        Spot s = TREE;
        for (int i = 0; i < 5; i++) {
            Look l = LOOKS[i];
            double a = Math.toRadians(-60 + i * 30);
            present(s.px(Math.sin(a) * 2.2, 2.5 + Math.cos(a) * 1.4), s.pz(Math.sin(a) * 2.2, 2.5 + Math.cos(a) * 1.4), s.yaw(), l, "Steve", "Alex", "any_time", "nice", gifts("minecraft:diamond"));
        }
        f.cmd("kill @e[type=item]");
        f.cmd("gamemode spectator @a");
        double ty = f.ground(s.px(0, 2.5), s.pz(0, 2.5));
        Cam a = Cam.look(s.px(-14, -26), ty + 22, s.pz(-14, -26), s.px(0, 6), ty + 2, s.pz(0, 6), 60);
        Cam b = Cam.look(s.px(-2, -6), ty + 3.2, s.pz(-2, -6), s.px(0, 2.5), ty + 0.6, s.pz(0, 2.5), 52);
        f.cmd("tp @a " + n(a.x()) + " " + n(a.y()) + " " + n(a.z()));
        f.waitChunks();
        Film.Shot shot = new Film.Shot("intro", 9.0).each((mc, t) -> Cam.now = dolly(a, b, t / 9.0));
        f.film(shot);
        Cam.now = null;
    }

    /** First person: place a present, fill it, design it, write the name, wrap it. */
    private void design() throws Exception {
        Spot s = DESIGN;
        stand(s, 0, 35);
        f.cmd("give @a christmaspresents:present 1");
        f.cmd("item replace entity @a hotbar.2 with minecraft:diamond 3");
        f.cmd("item replace entity @a hotbar.3 with minecraft:cookie 6");
        f.cmd("item replace entity @a hotbar.4 with minecraft:music_disc_cat 1");
        f.cmd("item replace entity @a hotbar.5 with minecraft:cake 1");
        f.cmd("kill @e[type=item]");
        f.hud(true);
        f.waitChunks();
        float yaw = s.yaw();
        // 1) look down at the ground, place it, open it (hand empty after placing)
        Film.Shot place = new Film.Shot("design-place", 3.0)
                .each((mc, t) -> Film.look(mc.player, yaw, (float) lerp(18, 48, smooth(t / 1.2))))
                .at(1.4, this::use)
                .at(2.2, this::use);
        f.film(place);
        f.ctx.waitTicks(4);
        // 2) the wrapping menu: gifts in, then the look
        int base = f.ctx.computeOnClient(mc -> ((AbstractContainerScreen<?>) mc.gui.screen()).getMenu().slots.size()) - 9;
        Mouse m = new Mouse();
        Film.Shot menu = new Film.Shot("design-menu", 15.0).each((mc, t) -> { });
        menu.cursor(m::apply);
        double t = 0.6;
        m.at(0, 960, 760);
        // shift-click four gifts from the hotbar (slots 2..5) into the present
        for (int i = 2; i <= 5; i++) {
            double[] p = slot(base + i);
            m.at(t, p[0], p[1]);
            double ct = t + 0.12;
            menu.at(ct - 0.05, () -> f.ctx.getInput().holdShift());
            menu.at(ct, this::click);
            menu.at(ct + 0.1, () -> f.ctx.getInput().releaseShift());
            menu.clicks.add(ct);
            t += 0.6;
        }
        t += 0.3;
        // every position read now, while the labels are the starting ones
        double[] pattern = widget("Button", "plain", 0), shape = widget("Button", "cube", 0), bowB = widget("Button", "bow", 0);
        // paper green (colour 2), ribbon gold (colour 4): swatches alternate paper, ribbon
        double[][] steps = {widget("Swatch", null, 4), widget("Swatch", null, 9), pattern, pattern, pattern, shape, bowB, bowB};
        double[] pause = {0.9, 0.9, 0.7, 0.55, 0.55, 0.8, 0.7, 0.6};
        for (int k = 0; k < steps.length; k++) {
            double[] p = steps[k];
            if (k > 0 && steps[k] == steps[k - 1]) t -= 0.15;
            m.at(t, p[0], p[1]);
            menu.at(t + 0.12, this::click);
            menu.clicks.add(t + 0.12);
            t += pause[k];
        }
        // name: click the box, type "Steve"
        double[] box = widget("EditBox", null, 0);
        m.at(t, box[0], box[1]);
        menu.at(t + 0.12, this::click);
        menu.clicks.add(t + 0.12);
        t += 0.45;
        for (char c : "Steve".toCharArray()) {
            menu.at(t, () -> f.ctx.getInput().typeChar(c));
            t += 0.16;
        }
        t += 0.5;
        double[] wrap = widget("Button", "wrap", 0);
        m.at(t, wrap[0], wrap[1]);
        menu.at(t + 0.15, this::click);
        menu.clicks.add(t + 0.15);
        f.film(menu);
        // 3) the wrapped present, a moment to look at it
        Film.Shot after = new Film.Shot("design-done", 3.0).each((mc, t2) -> Film.look(mc.player, yaw, (float) lerp(48, 40, smooth(t2 / 3))));
        after.warm = 3;
        f.film(after);
        f.hud(false);
    }

    /** A row of very different presents, the camera gliding along it. */
    private void gallery() throws Exception {
        Spot s = TREE;
        String[] names = {"Steve", "Alex", "Noor", "Kai", "Lena", "Max", "Mia", "Leo"};
        for (int i = 0; i < LOOKS.length; i++) {
            double right = -5.25 + i * 1.5;
            present(s.px(right, 3), s.pz(right, 3), s.yaw(), LOOKS[i], names[i], "Steve", "any_time", "nice", gifts("minecraft:diamond"));
        }
        f.cmd("kill @e[type=item]");
        f.cmd("gamemode spectator @a");
        double y = f.ground(s.px(0, 3), s.pz(0, 3));
        Cam a = Cam.look(s.px(-6.5, 0.6), y + 1.2, s.pz(-6.5, 0.6), s.px(-4.2, 3), y + 0.35, s.pz(-4.2, 3), 48);
        Cam b = Cam.look(s.px(4.5, 0.6), y + 1.2, s.pz(4.5, 0.6), s.px(6.8, 3), y + 0.35, s.pz(6.8, 3), 48);
        f.cmd("tp @a " + n(s.px(0, 0)) + " " + n(y + 1) + " " + n(s.pz(0, 0)));
        f.waitChunks();
        f.film(new Film.Shot("gallery", 9.0).each((mc, t) -> Cam.now = dolly(a, b, t / 9.0)));
        Cam.now = null;
    }

    /** First person: walk up, open it, the gifts pop out. */
    private void openFirstPerson() throws Exception {
        Spot s = OPEN;
        int[] p = present(s.px(0, 2.2), s.pz(0, 2.2), s.yaw(), LOOKS[1], "Steve", "Alex", "any_time", "nice",
                gifts("minecraft:diamond*3", "minecraft:cookie*8", "minecraft:music_disc_cat", "minecraft:golden_apple*2"));
        stand(s, 0, 30);
        f.cmd("kill @e[type=item]");
        f.hud(true);
        f.waitChunks();
        float yaw = s.yaw();
        Film.Shot shot = new Film.Shot("open", 6.0)
                .each((mc, t) -> { if (t < 0.8) Film.look(mc.player, yaw, (float) lerp(18, 30, smooth(t / 0.8))); })
                .at(0.9, this::use);
        f.film(shot);
        f.hud(false);
        f.cmd("kill @e[type=item]");
        f.cmd("setblock " + p[0] + " " + p[1] + " " + p[2] + " air");
    }

    /** Third person, camera circling slowly while the player unwraps it. */
    private void openThirdPerson() throws Exception {
        Spot s = OPEN;
        int[] p = present(s.px(0, 1.6), s.pz(0, 1.6), s.yaw(), LOOKS[2], "Steve", "Alex", "any_time", "nice",
                gifts("minecraft:diamond*3", "minecraft:cake", "minecraft:music_disc_cat", "minecraft:emerald*5"));
        stand(s, 0, 25);
        f.cmd("kill @e[type=item]");
        f.waitChunks();
        double cx = s.px(0, 0.8), cz = s.pz(0, 0.8), cy = f.ground(cx, cz) + 0.9;
        double start = s.yaw() + 140;
        f.film(new Film.Shot("open3", 6.0)
                .each((mc, t) -> Cam.now = orbit(cx, cy, cz, 3.4, 0.9, start + t * 9, 50))
                .at(0.8, this::use));
        Cam.now = null;
        f.cmd("kill @e[type=item]");
        f.cmd("setblock " + p[0] + " " + p[1] + " " + p[2] + " air");
    }

    /** Not yours: it bumps you back and says whose it is. */
    private void notYours() throws Exception {
        Spot s = OPEN;
        int[] p = present(s.px(0, 2), s.pz(0, 2), s.yaw(), LOOKS[4], "Alex", "Noor", "any_time", "nice", gifts("minecraft:diamond"));
        stand(s, 0, 28);
        f.hud(true);
        f.waitChunks();
        float yaw = s.yaw();
        f.film(new Film.Shot("notyours", 4.5).at(0.8, this::use));
        f.hud(false);
        f.cmd("setblock " + p[0] + " " + p[1] + " " + p[2] + " air");
    }

    /** Locked until Christmas Day: wobble and the days left. */
    private void lock() throws Exception {
        Spot s = OPEN;
        int[] p = present(s.px(0, 2), s.pz(0, 2), s.yaw(), LOOKS[5], "Steve", "Alex", "christmas_day", "nice", gifts("minecraft:diamond"));
        stand(s, 0, 28);
        f.hud(true);
        f.waitChunks();
        f.film(new Film.Shot("lock", 4.5).at(0.8, this::use));
        f.hud(false);
        f.cmd("setblock " + p[0] + " " + p[1] + " " + p[2] + " air");
    }

    /** The three pranks, first person, one after another. */
    private void naughty() throws Exception {
        Spot s = PRANK;
        String[] pranks = {"coal", "snowball", "jack_in_the_box"};
        for (int i = 0; i < pranks.length; i++) {
            int[] p = present(s.px(0, 2.2), s.pz(0, 2.2), s.yaw(), LOOKS[(i * 3 + 2) % LOOKS.length], "Steve", "Alex", "any_time", pranks[i],
                    gifts("minecraft:cookie*4"));
            stand(s, 0, 28);
            f.cmd("kill @e[type=item]");
            f.hud(true);
            f.waitChunks();
            float yaw = s.yaw();
            f.film(new Film.Shot("naughty-" + pranks[i], 5.0)
                    .each((mc, t) -> { if (t < 0.6) Film.look(mc.player, yaw, 28); })
                    .at(0.7, this::use));
            f.hud(false);
            f.cmd("kill @e[type=item]");
            f.cmd("setblock " + p[0] + " " + p[1] + " " + p[2] + " air");
            f.cmd("effect clear @a");
            f.ctx.waitTicks(80);
        }
    }

    /** Night: presents under the tree, the camera slowly rising away. */
    private void outro() throws Exception {
        Spot s = TREE;
        for (int i = 0; i < 6; i++) {
            Look l = LOOKS[(i + 2) % LOOKS.length];
            double a = Math.toRadians(-75 + i * 30);
            present(s.px(Math.sin(a) * 2.4, 2.5 + Math.cos(a) * 1.5), s.pz(Math.sin(a) * 2.4, 2.5 + Math.cos(a) * 1.5), s.yaw(), l, "Steve", "Alex", "any_time", "nice", gifts("minecraft:diamond"));
        }
        f.cmd("kill @e[type=item]");
        f.cmd("gamemode spectator @a");
        double ty = f.ground(s.px(0, 2.5), s.pz(0, 2.5));
        Cam a = Cam.look(s.px(0, -2.5), ty + 1.4, s.pz(0, -2.5), s.px(0, 2.5), ty + 0.5, s.pz(0, 2.5), 50);
        Cam b = Cam.look(s.px(1.5, -9), ty + 6, s.pz(1.5, -9), s.px(0, 3), ty + 1.5, s.pz(0, 3), 56);
        f.cmd("tp @a " + n(a.x()) + " " + n(a.y()) + " " + n(a.z()));
        f.waitChunks();
        f.film(new Film.Shot("outro", 9.0).each((mc, t) -> Cam.now = dolly(a, b, t / 9.0)));
        Cam.now = null;
    }
}
