package film;

/** Where a frame is filmed from; null leaves the camera with the player. */
public record Cam(double x, double y, double z, float yaw, float pitch, float fov, boolean detached) {
    public static volatile Cam now;

    /** A camera at (x, y, z) looking at the point (tx, ty, tz). */
    public static Cam look(double x, double y, double z, double tx, double ty, double tz, float fov) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        return new Cam(x, y, z, yaw, pitch, fov, true);
    }
}
