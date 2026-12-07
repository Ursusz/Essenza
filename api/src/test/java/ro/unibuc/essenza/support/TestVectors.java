package ro.unibuc.essenza.support;

/**
 * 1024-d unit vectors with a known cosine similarity to the query {@link #query()} (= e0):
 * {@code similarTo(c, axis)} = c·e0 + √(1−c²)·e_axis, so its similarity to the query is exactly c.
 */
public final class TestVectors {

    public static final int DIMENSIONS = 1024;

    private TestVectors() {
    }

    public static float[] query() {
        float[] v = new float[DIMENSIONS];
        v[0] = 1;
        return v;
    }

    public static float[] similarTo(double cosine, int axis) {
        if (axis < 1 || axis >= DIMENSIONS) {
            throw new IllegalArgumentException("axis must be in [1, " + DIMENSIONS + ")");
        }
        float[] v = new float[DIMENSIONS];
        v[0] = (float) cosine;
        v[axis] = (float) Math.sqrt(1 - cosine * cosine);
        return v;
    }

    public static String toJson(float[] vector) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < vector.length; i++) {
            json.append(i == 0 ? "" : ",").append(vector[i]);
        }
        return json.append(']').toString();
    }
}
