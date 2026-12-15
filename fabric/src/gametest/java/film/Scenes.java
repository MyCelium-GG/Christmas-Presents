package film;

/** The scenes of the Christmas Presents showcase. */
final class Scenes {
    private final Film f;

    Scenes(Film film) {
        f = film;
    }

    void run(String job) throws Exception {
        throw new IllegalArgumentException("Unknown scene " + job);
    }
}
