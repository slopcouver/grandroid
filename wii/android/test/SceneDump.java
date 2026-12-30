package ca.grandroid.wiitest;
import java.util.Arrays;
/** Prints the graphics test's own shapes, positions and shaders for scene-check.cjs, which draws them in a browser. */
public class SceneDump {
    static String q(String s) { return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""; }
    public static void main(String[] a) {
        StringBuilder s = new StringBuilder("{\"v\":" + q(Scene.OBJECT_V) + ",\"f\":" + q(Scene.OBJECT_F) + ",\"fv\":" + q(Scene.FULL_V) + ",\"ff\":" + q(Scene.FULL_F));
        s.append(",\"points\":").append(Arrays.toString(Scene.points())).append(",\"corners\":").append(Arrays.toString(Scene.corners())).append(",\"ground\":").append(Arrays.toString(Scene.GROUND));
        s.append(",\"eye\":").append(Arrays.toString(Scene.EYE)).append(",\"camera\":").append(Arrays.toString(Scene.camera(1280 / 720f))).append(",\"tex\":").append(Arrays.toString(Scene.texture())).append(",\"sets\":{");
        for (int n : new int[] {10, 75, 300}) { s.append(n == 10 ? "" : ",").append("\"").append(n).append("\":["); for (int i = 0; i < n; i++) { float[] m = new float[16], c = new float[3]; Scene.place(i, n, 2.5, m, c); s.append(i == 0 ? "" : ",").append("[").append(Arrays.toString(m)).append(",").append(Arrays.toString(c)).append("]"); } s.append("]"); }
        System.out.println(s.append("}}"));
    }
}
