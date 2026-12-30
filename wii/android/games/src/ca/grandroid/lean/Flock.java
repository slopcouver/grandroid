package ca.grandroid.lean;

/** The owl that dances in Boots and Feathers and rides in Ducks in a Row, and a plain box. No Android in here. */
abstract class Flock extends Shapes {
    Flock(int meshes, int most) { super(meshes, most); }
    private static final float[] body = {.80f, .76f, .70f}, wing = {.60f, .54f, .48f}, pale = {.98f, .94f, .86f}, dark = {.08f, .07f, .09f};
    void owlShape() {
        lathe(new float[] {0, 0, .24f, .02f, .33f, .14f, .37f, .32f, .355f, .52f, .335f, .68f, .29f, .84f, .17f, .95f, 0, .98f}, 16, 0, 0, 0, 1, 1, .92f, 0, body, -.14f);
        for (int i = -1; i <= 1; i++) lathe(new float[] {0, 0, .07f, .10f, .06f, .26f, 0, .32f}, 8, i * .10f, .06f, .33f, 1, 1, .5f, (float) Math.PI + i * -.25f, wing, -.1f);     // tail
        for (int r = 0; r < 3; r++) for (int i = 0; i < 4 - r % 2; i++) lathe(ball(2), 5, (i - (3 - r % 2) / 2f) * .13f, .34f + r * .12f, .335f - Math.abs(i - (3 - r % 2) / 2f) * .022f - r * .006f, .035f, .022f, .014f, 0, wing, 0);
        lathe(new float[] {.325f, .60f, .345f, .64f, .325f, .69f}, 16, 0, 0, 0, 1, 1, .94f, 0, new float[] {.90f, .25f, .20f}, -.12f);      // neckerchief
        lathe(ball(8), 12, 0, .34f, -.20f, .24f, .27f, .17f, 0, pale, -.12f);                                                                 // its front, for the one that faces you
        for (int s = -1; s <= 1; s += 2) {
            lathe(ball(6), 12, s * .125f, .745f, -.255f, .125f, .118f, .07f, 0, pale, -.2f);
            lathe(ball(5), 10, s * .120f, .745f, -.305f, .066f, .076f, .035f, 0, dark, 0);
            lathe(ball(3), 6, s * .120f + .022f, .775f, -.338f, .016f, .016f, .01f, 0, pale, -.6f);
        }
        lathe(new float[] {0, -.10f, .035f, -.02f, .04f, .03f, 0, .05f}, 8, 0, .675f, -.335f, 1, 1, .8f, 0, new float[] {1, .66f, .20f}, -.2f);
    }
    void wingShape() {
        lathe(new float[] {0, 0, .10f, .10f, .125f, .26f, .09f, .44f, 0, .54f}, 10, 0, .04f, 0, .8f, 1, 1.15f, (float) Math.PI, wing, -.12f);
    }
    void hatShape() {
        lathe(new float[] {.10f, .02f, .46f, 0, .47f, .02f, .24f, .05f, .235f, .12f, .20f, .27f, .10f, .30f, 0, .27f}, 20, 0, 0, 0, 1.08f, 1, .92f, 0, new float[] {1, 1, 1}, -.16f);
        lathe(new float[] {.247f, .055f, .245f, .11f}, 20, 0, 0, 0, 1.09f, 1, .94f, 0, new float[] {.14f, .09f, .10f}, 0);
    }
    void slab(float x0, float x1, float y0, float y1, float z0, float z1, float[] c, float g) {
        float[][] n = {{0, 0, 1}, {0, 1, 0}, {1, 0, 0}, {-1, 0, 0}};
        float[][][] q = {{{x0, y0, z1}, {x1, y0, z1}, {x0, y1, z1}, {x1, y1, z1}}, {{x0, y1, z1}, {x1, y1, z1}, {x0, y1, z0}, {x1, y1, z0}}, {{x1, y0, z1}, {x1, y0, z0}, {x1, y1, z1}, {x1, y1, z0}}, {{x0, y0, z0}, {x0, y0, z1}, {x0, y1, z0}, {x0, y1, z1}}};
        for (int i = 0; i < 4; i++) { int a = nv; for (float[] p : q[i]) point(p[0], p[1], p[2], n[i][0], n[i][1], n[i][2], c[0], c[1], c[2], g); tri(a, a + 1, a + 2); tri(a + 2, a + 1, a + 3); }
    }
}
