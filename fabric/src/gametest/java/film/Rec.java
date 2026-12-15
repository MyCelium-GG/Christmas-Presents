package film;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.GpuFence;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;

/**
 * Renders single frames on demand (at a chosen point between two game ticks), reads them back
 * straight away and streams them into ffmpeg. The film has its own clock: 60 frames a second,
 * no matter how long a frame takes to draw.
 */
public final class Rec {
    public static final int FPS = 60;
    /** Frames drawn per game tick (20 ticks a second). */
    public static final int SUB = FPS / 20;
    public static volatile boolean skipLoop;
    public static volatile boolean clock;
    static long frame;

    private Process ffmpeg;
    private OutputStream out;
    private BufferedWriter meta;
    private byte[] row;
    private final List<String> metaLine = new ArrayList<>();

    /** Shader clock in nanoseconds: starts high so nothing divides by zero. */
    public static long nanos() {
        return 100_000_000_000L + frame * 1_000_000_000L / FPS;
    }

    /** Starts a clip: raw frames go to ffmpeg, which writes a high quality H.264 file. */
    public void start(Path file, int w, int h) throws IOException {
        Files.createDirectories(file.getParent());
        ffmpeg = new ProcessBuilder("ffmpeg", "-loglevel", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgba",
                "-s", w + "x" + h, "-r", String.valueOf(FPS), "-i", "-", "-vf", "vflip", "-c:v", "libx264", "-preset", "medium",
                "-crf", "12", "-pix_fmt", "yuv420p", file.toString()).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.INHERIT).start();
        out = ffmpeg.getOutputStream();
        meta = Files.newBufferedWriter(Path.of(file.toString().replaceAll("\\.mp4$", ".csv")));
        meta.write("frame,cursor_x,cursor_y,cursor,click\n");
    }

    public void finish() throws IOException, InterruptedException {
        out.close();
        meta.close();
        int code = ffmpeg.waitFor();
        if (code != 0) throw new IOException("ffmpeg exit " + code);
    }

    /** Extra columns for this frame's line in the side file: the cursor the editor draws. */
    public void note(double cx, double cy, boolean cursor, boolean click) {
        metaLine.clear();
        metaLine.add(String.format(Locale.ROOT, "%.1f", cx));
        metaLine.add(String.format(Locale.ROOT, "%.1f", cy));
        metaLine.add(cursor ? "1" : "0");
        metaLine.add(click ? "1" : "0");
    }

    /** Draws one frame on the client thread at {@code partial} between the last two ticks and returns its pixels (bottom row first). */
    public static ByteBuffer draw(Minecraft mc, float partial) {
        DeltaTracker dt = new DeltaTracker() {
            @Override public float getGameTimeDeltaTicks() { return 1f / SUB; }
            @Override public float getGameTimeDeltaPartialTick(boolean ignoreFrozen) { return partial; }
            @Override public float getRealtimeDeltaTicks() { return 1f / SUB; }
        };
        mc.gameRenderer.update(dt);
        mc.gameRenderer.extract(dt, true);
        mc.gameRenderer.render();
        var device = RenderSystem.getDevice();
        device.createCommandEncoder().submit();
        GpuTexture tex = mc.gameRenderer.mainRenderTarget().getColorTexture();
        int w = tex.getWidth(0), h = tex.getHeight(0), bytes = tex.getFormat().blockSize();
        GpuBuffer buf = device.createBuffer(() -> "film frame", GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_MAP_READ, (long) w * h * bytes);
        CommandEncoder enc = device.createCommandEncoder();
        enc.copyTextureToBuffer(tex, buf, 0, () -> { }, 0);
        GpuFence fence = enc.createFence();
        enc.submit();
        fence.awaitCompletion(GpuFence.NO_TIMEOUT);
        fence.close();
        ByteBuffer copy = ByteBuffer.allocate(w * h * 4);
        try (var view = buf.map(true, false)) {
            ByteBuffer data = view.data();
            if (bytes == 4) {
                copy.put(data.duplicate().limit(w * h * 4));
            } else {
                throw new IllegalStateException("Unexpected colour format, " + bytes + " bytes a pixel");
            }
        }
        buf.close();
        copy.flip();
        frame++;
        return copy;
    }

    public void write(ByteBuffer pixels, long index) throws IOException {
        if (row == null || row.length != pixels.remaining()) row = new byte[pixels.remaining()];
        pixels.get(row);
        out.write(row);
        meta.write(index + (metaLine.isEmpty() ? ",0,0,0,0" : "," + String.join(",", metaLine)) + "\n");
    }

    /** Writes one PNG still through ffmpeg (half size when small is set). */
    public static void still(ByteBuffer pixels, int w, int h, Path file, boolean small) throws IOException, InterruptedException {
        Files.createDirectories(file.getParent());
        Process p = new ProcessBuilder("ffmpeg", "-loglevel", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", w + "x" + h,
                "-i", "-", "-frames:v", "1", "-vf", small ? "vflip,scale=960:-1" : "vflip", file.toString())
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.INHERIT).start();
        byte[] all = new byte[pixels.remaining()];
        pixels.get(all);
        try (OutputStream o = p.getOutputStream()) {
            o.write(all);
        }
        p.waitFor();
    }
}
