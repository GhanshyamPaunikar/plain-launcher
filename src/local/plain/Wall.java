package local.plain;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import java.io.*;
import java.util.Random;
import local.plain.rules.Tint;

/**
 * Wallpapers. All but your own photo are drawn from the theme's colours, so they suit every theme and add nothing to the app's size.
 * They stay faint on purpose: words have to be readable on top.
 */
final class Wall extends Drawable {
    static final String[][] ALL = {{"none", "None"}, {"dawn", "Dawn"}, {"moon", "Moon"}, {"dunes", "Dunes"}, {"ridges", "Ridges"}, {"stars", "Stars"}, {"ripples", "Ripples"}, {"contours", "Contours"}, {"dots", "Dots"}};

    private final String id;
    private final int back, text, accent, veil;
    private final Bitmap photo;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);

    Wall(Context c, String id, Look l) {
        this.id = id; back = l.back; text = l.text; accent = l.accent;
        photo = id.equals("photo") ? photo(c) : null;
        veil = Tint.alpha(back, Store.get(c, "wallDim", 45) / 100.0);
    }
    static Wall now(Context c) { return new Wall(c, Look.now(c).wall, Look.now(c)); }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        float w = b.width(), h = b.height();
        c.save();
        c.clipRect(b);
        c.translate(b.left, b.top);
        c.drawColor(back);
        p.setStyle(Paint.Style.FILL); p.setShader(null);
        Random r = new Random(7); // The same picture every time.
        switch (id) {
            case "dawn":
                p.setColor(Color.BLACK);
                p.setShader(new LinearGradient(0, h * 0.25f, 0, h, new int[]{back, Tint.mix(back, accent, 0.10), Tint.mix(back, accent, 0.34)}, new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
                break;
            case "moon":
                p.setColor(Tint.mix(back, accent, 0.05)); c.drawCircle(w * 0.80f, h * 0.17f, w * 0.44f, p);
                p.setColor(Tint.mix(back, accent, 0.11)); c.drawCircle(w * 0.80f, h * 0.17f, w * 0.30f, p);
                break;
            case "dunes":
                for (int i = 0; i < 4; i++) {
                    p.setColor(Tint.mix(back, i % 2 == 0 ? accent : text, 0.05 + 0.045 * i));
                    float top = h * (0.60f + i * 0.10f), lift = h * 0.07f, lean = (i % 2 == 0 ? 1 : -1) * w * 0.18f;
                    Path d = new Path();
                    d.moveTo(0, top + lift * (i % 2 == 0 ? 1 : 0.1f));
                    d.cubicTo(w * 0.35f + lean, top - lift, w * 0.6f + lean, top + lift * 1.6f, w, top + lift * (i % 2 == 0 ? -0.2f : 0.9f));
                    d.lineTo(w, h); d.lineTo(0, h); d.close();
                    c.drawPath(d, p);
                }
                break;
            case "ridges":
                for (int i = 0; i < 4; i++) {
                    p.setColor(Tint.mix(back, accent, 0.06 + 0.055 * i));
                    float base = h * (0.62f + i * 0.09f), rough = h * (0.05f - i * 0.006f);
                    Path d = new Path();
                    d.moveTo(0, h);
                    double a = r.nextDouble() * 6, k = r.nextDouble() * 6;
                    for (int s = 0; s <= 60; s++) {
                        double x = s / 60.0;
                        d.lineTo((float) (x * w), (float) (base - rough * (Math.sin(x * 7 + a) + 0.5 * Math.sin(x * 17 + k) + 0.22 * Math.sin(x * 41 + a * k))));
                    }
                    d.lineTo(w, h); d.close();
                    c.drawPath(d, p);
                }
                break;
            case "stars":
                for (int i = 0; i < 110; i++) {
                    float size = w * (i % 17 == 0 ? 0.0052f : i % 5 == 0 ? 0.0034f : 0.0021f);
                    p.setColor(Tint.mix(back, i % 9 == 0 ? accent : text, 0.18 + 0.38 * r.nextDouble()));
                    c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, size, p);
                }
                break;
            case "ripples":
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1, w * 0.0035f));
                for (int i = 1; i < 16; i++) { p.setColor(Tint.mix(back, accent, Math.max(0.04, 0.30 - i * 0.017))); c.drawCircle(w * 0.92f, h * 0.90f, w * 0.085f * i, p); }
                break;
            case "contours":
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1, w * 0.003f));
                for (int i = 1; i < 22; i++) {
                    p.setColor(Tint.mix(back, text, i % 5 == 0 ? 0.20 : 0.11));
                    Path d = new Path();
                    for (int s = 0; s <= 120; s++) {
                        double a = s / 120.0 * 2 * Math.PI, far = w * 0.07 * i * (1 + 0.20 * Math.sin(2 * a + 1) + 0.10 * Math.sin(3 * a + i * 0.12) + 0.05 * Math.sin(5 * a));
                        float x = (float) (w * 0.24 + far * Math.cos(a)), y = (float) (h * 0.72 + far * Math.sin(a));
                        if (s == 0) d.moveTo(x, y); else d.lineTo(x, y);
                    }
                    c.drawPath(d, p);
                }
                break;
            case "dots":
                float gap = w / 15;
                for (float y = gap / 2; y < h; y += gap) for (float x = gap / 2; x < w; x += gap) {
                    p.setColor(Tint.mix(back, text, 0.08 + 0.16 * (y / h)));
                    c.drawCircle(x, y, Math.max(1, w * 0.0035f), p);
                }
                break;
            case "photo":
                if (photo == null) break;
                float z = Math.max(w / photo.getWidth(), h / photo.getHeight());
                RectF to = new RectF((w - photo.getWidth() * z) / 2, (h - photo.getHeight() * z) / 2, (w + photo.getWidth() * z) / 2, (h + photo.getHeight() * z) / 2);
                p.setColor(Color.BLACK);
                c.drawBitmap(photo, null, to, p);
                c.drawColor(veil);
                break;
            default:
        }
        c.restore();
    }
    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }

    private static Bitmap kept;
    private static File file(Context c) { return new File(c.getFilesDir(), "wall.jpg"); }
    private static Bitmap photo(Context c) { return kept == null ? kept = BitmapFactory.decodeFile(file(c).getPath()) : kept; }
    static boolean hasPhoto(Context c) { return file(c).exists(); }

    /** Keeps a copy just big enough for this screen, so the original can be moved or deleted. */
    static boolean keep(Context c, Uri from) {
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
        try {
            Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), from), (d, info, s) -> {
                double z = Math.max((double) m.widthPixels / info.getSize().getWidth(), (double) m.heightPixels / info.getSize().getHeight());
                if (z < 1) d.setTargetSize((int) Math.ceil(info.getSize().getWidth() * z), (int) Math.ceil(info.getSize().getHeight() * z));
                d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
            try (OutputStream o = new FileOutputStream(file(c))) { b.compress(Bitmap.CompressFormat.JPEG, 92, o); }
            kept = b;
            return true;
        } catch (IOException | RuntimeException e) { android.util.Log.w("Plain", "photo", e); return false; }
    }

    /** Puts the same picture behind the phone's own lock screen and pages. */
    static boolean setAsPhones(Context c) {
        android.util.DisplayMetrics m = new android.util.DisplayMetrics();
        c.getSystemService(android.view.WindowManager.class).getDefaultDisplay().getRealMetrics(m);
        Bitmap b = Bitmap.createBitmap(m.widthPixels, m.heightPixels, Bitmap.Config.ARGB_8888);
        Wall w = now(c);
        w.setBounds(0, 0, b.getWidth(), b.getHeight());
        w.draw(new Canvas(b));
        try { android.app.WallpaperManager.getInstance(c).setBitmap(b); return true; }
        catch (IOException | RuntimeException e) { android.util.Log.w("Plain", "wallpaper", e); return false; }
    }
}
