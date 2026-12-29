package com.zakponeck.tulibroflow;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.UiModeManager;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.view.ContextThemeWrapper;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfRenderer;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.text.Editable;
import android.text.TextUtils;
import android.text.InputType;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.AlignmentSpan;
import android.text.style.BackgroundColorSpan;
import android.view.ActionMode;
import android.view.Menu;
import android.view.MenuItem;
import android.text.style.ImageSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.github.junrar.Archive;
import com.github.junrar.ArchiveOptions;
import com.github.junrar.rarfile.FileHeader;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import java.util.Calendar;
import java.util.HashSet;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Tu Libro Flow — lector propio de Brandon (zakponeck).
 * EPUB, PDF, TXT y CBZ con biblioteca, temas, marcadores y lectura en voz alta.
 * Código original, sin copiar código ni recursos de Moon+ Reader ni de otra app.
 */
public class MainActivity extends Activity {

    private static final int REQ_IMPORT = 1001;
    private static final int REQ_EXPORT = 1002;
    private static final int REQ_BACKUP = 1003;
    private static final int REQ_COVER = 1004;
    private static final int REQ_ZIP_EXPORT = 1005;
    private static final int REQ_ZIP_IMPORT = 1006;
    private static final int REQ_TREE = 1007;
    private static final int REQ_SCAN_PERM = 1008;
    private static final int REQ_FONT = 1009;

    // ---------- Modelos ----------
    static class Book {
        String id = UUID.randomUUID().toString();
        String title = "Sin título";
        String author = "";
        String format = "TXT";
        String fileName = "";
        String coverName = "";
        long added = System.currentTimeMillis();
        long lastRead = 0;
        long size = 0;
        double progress = 0;
        int unit = 0;              // capítulo o página
        double unitRatio = 0;      // scroll dentro del capítulo
        int totalUnits = 0;
        boolean favorite = false;
        boolean finished = false;
        long readingMillis = 0;
        String collection = "";
        String series = "";
        String tags = "";
        String sourcePath = "";
        int rating = 0;            // 0 sin calificar, 1..5 estrellas
        String status = "";        // Quiero leer / Leyendo / Pausado / Terminado
        boolean hidden = false;    // privado con PIN
        transient String searchCache = null;   // título+autor+… sin acentos
        transient int searchCacheKey = 0;

        JSONObject toJson() throws Exception {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("title", title); o.put("author", author);
            o.put("format", format); o.put("fileName", fileName); o.put("coverName", coverName);
            o.put("added", added); o.put("lastRead", lastRead); o.put("size", size);
            o.put("progress", progress); o.put("unit", unit); o.put("unitRatio", unitRatio);
            o.put("totalUnits", totalUnits); o.put("favorite", favorite);
            o.put("finished", finished); o.put("readingMillis", readingMillis);
            o.put("collection", collection); o.put("tags", tags); o.put("sourcePath", sourcePath); o.put("series", series);
            o.put("rating", rating); o.put("status", status); o.put("hidden", hidden);
            return o;
        }
        static Book fromJson(JSONObject o) {
            Book b = new Book();
            b.id = o.optString("id", b.id); b.title = o.optString("title", "Sin título");
            b.author = o.optString("author", ""); b.format = o.optString("format", "TXT");
            b.fileName = o.optString("fileName", ""); b.coverName = o.optString("coverName", "");
            b.added = o.optLong("added", 0); b.lastRead = o.optLong("lastRead", 0);
            b.size = o.optLong("size", 0); b.progress = o.optDouble("progress", 0);
            b.unit = o.optInt("unit", 0); b.unitRatio = o.optDouble("unitRatio", 0);
            b.totalUnits = o.optInt("totalUnits", 0); b.favorite = o.optBoolean("favorite", false);
            b.finished = o.optBoolean("finished", false); b.readingMillis = o.optLong("readingMillis", 0);
            b.collection = o.optString("collection", ""); b.tags = o.optString("tags", "");
            b.sourcePath = o.optString("sourcePath", ""); b.series = o.optString("series", "");
            b.rating = Math.max(0, Math.min(5, o.optInt("rating", 0)));
            b.status = o.optString("status", ""); b.hidden = o.optBoolean("hidden", false);
            return b;
        }
    }

    static class Bookmark {
        String id = UUID.randomUUID().toString();
        String bookId = "";
        int unit = 0;
        double ratio = 0;
        String label = "";
        String note = "";
        long time = System.currentTimeMillis();
        JSONObject toJson() throws Exception {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("bookId", bookId); o.put("unit", unit);
            o.put("ratio", ratio); o.put("label", label); o.put("note", note); o.put("time", time);
            return o;
        }
        static Bookmark fromJson(JSONObject o) {
            Bookmark m = new Bookmark();
            m.id = o.optString("id", m.id); m.bookId = o.optString("bookId", "");
            m.unit = o.optInt("unit", 0); m.ratio = o.optDouble("ratio", 0);
            m.label = o.optString("label", ""); m.note = o.optString("note", "");
            m.time = o.optLong("time", 0);
            return m;
        }
    }

    static class Highlight {
        String id = UUID.randomUUID().toString();
        String bookId = ""; int unit = 0; String text = ""; String note = "";
        String color = "Amarillo"; String style = "Fondo"; String category = "General";
        long time = System.currentTimeMillis();
        JSONObject toJson() throws Exception { JSONObject o=new JSONObject();
            o.put("id",id);o.put("bookId",bookId);o.put("unit",unit);o.put("text",text);
            o.put("note",note);o.put("color",color);o.put("style",style);o.put("category",category);
            o.put("time",time); return o; }
        static Highlight fromJson(JSONObject o){ Highlight h=new Highlight();
            h.id=o.optString("id",h.id);h.bookId=o.optString("bookId","");h.unit=o.optInt("unit",0);
            h.text=o.optString("text","");h.note=o.optString("note","");h.color=o.optString("color","Amarillo");
            h.style=o.optString("style","Fondo");h.category=o.optString("category","General");
            h.time=o.optLong("time",0); return h; }
    }

    static class Theme {
        final String name; final int bg, surface, text, muted, accent, onAccent;
        Theme(String n, int bg, int s, int t, int m, int a, int oa) {
            name = n; this.bg = bg; surface = s; text = t; muted = m; accent = a; onAccent = oa;
        }
    }
    private static final Theme[] THEMES = {
        new Theme("Claro naranja", 0xFFFFF7ED, 0xFFFFFFFF, 0xFF2B1608, 0xFF8A6A55, 0xFFEA580C, 0xFFFFFFFF),
        new Theme("Sepia", 0xFFF4E8D0, 0xFFFBF3DE, 0xFF3E2A16, 0xFF8C7355, 0xFF9A5B13, 0xFFFFFFFF),
        new Theme("Papel", 0xFFFDFDF8, 0xFFFFFFFF, 0xFF1A1A1A, 0xFF777777, 0xFF374151, 0xFFFFFFFF),
        new Theme("Oscuro", 0xFF17120E, 0xFF241C15, 0xFFF3E7D7, 0xFFB09A83, 0xFFF59E0B, 0xFF1A1206),
        new Theme("AMOLED", 0xFF000000, 0xFF111111, 0xFFF5F5F5, 0xFF9CA3AF, 0xFFFB923C, 0xFF1A1206),
        new Theme("Verde descanso", 0xFFDCE8D4, 0xFFEAF2E2, 0xFF1E3318, 0xFF5F7A55, 0xFF3F7A2E, 0xFFFFFFFF),
        new Theme("Azul noche", 0xFF0F1B2D, 0xFF182A42, 0xFFE6EEF8, 0xFF93A9C4, 0xFF38BDF8, 0xFF06202E),
        new Theme("Dorado", 0xFF201806, 0xFF2E2208, 0xFFF7E7BC, 0xFFC2A55C, 0xFFD4AF37, 0xFF201806),
        new Theme("Material 3 expresivo", 0xFFFFF1E6, 0xFFFFFFFF, 0xFF2B1608, 0xFF7A5C48, 0xFFEA580C, 0xFFFFFFFF),
        new Theme("E-Ink blanco y negro", 0xFFFFFFFF, 0xFFFFFFFF, 0xFF000000, 0xFF444444, 0xFF000000, 0xFFFFFFFF),
    };
    private static final int THEME_EINK = 9;

    private SharedPreferences prefs;
    // CopyOnWrite: el escaneo/importación agregan desde hilos de fondo
    // mientras la biblioteca se dibuja; iterar nunca debe cerrar la app.
    private final List<Book> books = new CopyOnWriteArrayList<>();
    private final List<Bookmark> bookmarks = new CopyOnWriteArrayList<>();
    private final List<Highlight> highlights = new CopyOnWriteArrayList<>();
    private boolean openingBook = false;
    private volatile boolean destruida = false;
    private Runnable pendingSearch;
    // Caché de portadas con techo: en teléfonos con mucha RAM no crece sin
    // límite y en equipos modestos no se come la memoria del lector.
    private final LruCache<String, Bitmap> coverCache = new LruCache<String, Bitmap>(
            (int) Math.max(4 * 1024 * 1024,
                    Math.min(24 * 1024 * 1024, Runtime.getRuntime().maxMemory() / 10))) {
        @Override protected int sizeOf(String key, Bitmap bmp) { return bmp.getByteCount(); }
    };
    // Páginas PDF/cómic ya renderizadas: volver atrás/adelante no re-decodifica.
    private final LruCache<String, Bitmap> pageCache = new LruCache<String, Bitmap>(
            (int) Math.max(12 * 1024 * 1024,
                    Math.min(32 * 1024 * 1024, Runtime.getRuntime().maxMemory() / 6))) {
        @Override protected int sizeOf(String key, Bitmap bmp) { return bmp.getByteCount(); }
    };
    private Book coverTarget;
    // Portadas fuera del hilo principal: 2 decodificaciones a la vez bastan
    // para desplazar fluido y gastan menos batería que 4.
    private final ExecutorService coverExecutor = Executors.newFixedThreadPool(2);
    // Una sola página a la vez: pasar rápido no encola renders viejos.
    private final ExecutorService pageExecutor = Executors.newSingleThreadExecutor();
    private int libraryGeneration = 0;   // invalida portadas de listas ya reemplazadas
    private int libraryLimit = 48;       // paginación de la biblioteca
    private String librarySignature = "";
    private String lastSaveSignature = null;
    // Guardado fuera del hilo principal: escribir 3 JSON + .bak + widget
    // (con decodificación de portada) en cada toque frenaba la biblioteca
    // y el lector. Se serializa aquí y el disco trabaja en segundo plano;
    // si llegan varios guardados seguidos solo se escribe el último.
    private final ExecutorService saveExecutor = Executors.newSingleThreadExecutor();
    private final Object saveLock = new Object();
    private String[] pendingSave = null;
    private boolean saveWriting = false;
    private String richCacheKey = "";
    private CharSequence richCache = null;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private String filter = "Todos";
    private String query = "";
    private int sortMode = 0; // 0 reciente, 1 título, 2 autor, 3 progreso
    private boolean gridMode = false;
    private boolean scanning = false;
    private boolean scanAfterPermission = false;
    private String scanStatus = "";

    // Lector
    private Book current;
    private List<String> chapterTitles = new ArrayList<>();
    private List<String> chapterTexts = new ArrayList<>();
    private List<String> cbzEntries = new ArrayList<>();
    private PdfRenderer pdf;
    private ParcelFileDescriptor pdfFd;
    private int unit = 0;
    private ScrollView readerScroll;
    private TextView readerText;
    private TouchImageView pageImage;
    private SeekBar progressSeek;
    private TextView progressLabel;
    private TextView readerTitle;
    private boolean rtl = false;
    private long readerStart = 0;
    private boolean autoScrolling = false;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private MediaSession mediaSession;
    private final List<String> ttsChunks = new ArrayList<>();
    private int ttsIndex = 0;
    private boolean ttsPlaying = false;
    private TextView ttsStatus;
    private CharSequence ttsBaseText;
    private float autoScrollAccum = 0f;
    private List<String> chapterHtmls = new ArrayList<>();
    private List<String> chapterHrefs = new ArrayList<>();
    private View readerTopBar, readerBottomBar;
    private boolean barsVisible = true;
    private boolean privateUnlocked = false;
    private TextView readerStatusLabel;
    private int lastDirection = 1;
    private long lastBreakReminder = 0;

    private boolean eink() { return prefs.getBoolean("einkMode", false); }

    // Ajustes por libro (tipo Pro): si están activos para el libro abierto,
    // sus valores ganan sobre los globales; si no, se usa lo global.
    private boolean perBookOn() {
        return current != null && prefs.getBoolean("perBook_" + current.id, false);
    }
    private String bookKey(String key) { return "book_" + current.id + "_" + key; }
    private int rInt(String key, int def) {
        if (perBookOn() && prefs.contains(bookKey(key))) return prefs.getInt(bookKey(key), def);
        return prefs.getInt(key, def);
    }
    private boolean rBool(String key, boolean def) {
        if (perBookOn() && prefs.contains(bookKey(key))) return prefs.getBoolean(bookKey(key), def);
        return prefs.getBoolean(key, def);
    }
    private void putRInt(String key, int v) {
        prefs.edit().putInt(perBookOn() ? bookKey(key) : key, v).apply();
    }
    private void putRBool(String key, boolean v) {
        prefs.edit().putBoolean(perBookOn() ? bookKey(key) : key, v).apply();
    }

    private static final String[] ACCENT_NAMES = {"Del tema", "Naranja", "Azul", "Verde", "Morado", "Rosa", "Dorado", "Rojo", "Turquesa"};
    private static final int[] ACCENT_COLORS = {0, 0xFFEA580C, 0xFF2563EB, 0xFF15803D, 0xFF7C3AED, 0xFFDB2777, 0xFFB45309, 0xFFB91C1C, 0xFF0E7490};

    private Theme theme() {
        Theme base;
        if (eink()) {
            base = THEMES[THEME_EINK];
        } else if (current != null && perBookOn() && prefs.contains(bookKey("theme"))) {
            int i = prefs.getInt(bookKey("theme"), 0);
            base = THEMES[Math.max(0, Math.min(THEMES.length - 1, i))];
        } else if (prefs.getBoolean("customTheme", false)) {
            base = new Theme("Personalizado", prefs.getInt("customBg", 0xFFFFF7ED),
                prefs.getInt("customSurface", 0xFFFFFFFF), prefs.getInt("customText", 0xFF2B1608),
                prefs.getInt("customText", 0xFF2B1608), prefs.getInt("customAccent", 0xFFEA580C), 0xFFFFFFFF);
        } else if (prefs.getBoolean("autoNight", false)
                && (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) >= 19
                    || Calendar.getInstance().get(Calendar.HOUR_OF_DAY) < 7)) {
            base = THEMES[3];
        } else {
            int i = prefs.getInt("theme", 0);
            if (i < 0 || i >= THEMES.length) i = 0;
            base = THEMES[i];
        }
        int accent = prefs.getInt("accentPreset", 0);
        if (!eink() && accent > 0 && accent < ACCENT_COLORS.length) {
            return new Theme(base.name, base.bg, base.surface, base.text, base.muted,
                    ACCENT_COLORS[accent], Color.WHITE);
        }
        return base;
    }
    private void applyBrightness() {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        int b = rInt("brightness", 0);
        lp.screenBrightness = b <= 0 ? -1f : Math.max(0.05f, Math.min(1f, b / 100f));
        getWindow().setAttributes(lp);
    }

    // Fondo del lector: liso, papel rayado, puntos, degradado o viñeta.
    private android.graphics.drawable.Drawable readerBackground(Theme t) {
        int style = eink() ? 0 : rInt("bgTexture", 0);
        if (style == 3) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{t.bg, blend(t.bg, t.accent, 0.16f), t.bg});
            return g;
        }
        if (style == 1 || style == 2 || style == 4) {
            int size = dp(28);
            Bitmap tile = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(tile);
            cv.drawColor(t.bg);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(Color.argb(style == 4 ? 26 : 42, Color.red(t.text), Color.green(t.text), Color.blue(t.text)));
            if (style == 1) {
                p.setStrokeWidth(Math.max(1, dp(1)));
                cv.drawLine(0, size - 1, size, size - 1, p);
            } else if (style == 2) {
                cv.drawCircle(size / 2f, size / 2f, Math.max(1.5f, dp(1)), p);
            } else {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(10));
                cv.drawCircle(size / 2f, size / 2f, size * 0.72f, p);
            }
            BitmapDrawable bd = new BitmapDrawable(getResources(), tile);
            bd.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
            return bd;
        }
        GradientDrawable plain = new GradientDrawable();
        plain.setColor(t.bg);
        return plain;
    }
    private int blend(int a, int b, float f) {
        return Color.rgb(
                (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * f),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * f),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f));
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (current != null && e.getAction() == KeyEvent.ACTION_DOWN) {
            // TV / teclado / plegable: flechas y RePág/AvPág pasan página.
            // En la biblioteca no se intercepta: ahí las flechas mueven el foco.
            int back = rtl && isPageFormat(current) ? 1 : -1;
            int fwd = rtl && isPageFormat(current) ? -1 : 1;
            // Si el foco está en un botón/seekbar, las flechas mueven el
            // foco (o ajustan la barra), no pasan página.
            View focused = getCurrentFocus();
            boolean controlFocused = focused instanceof Button
                    || focused instanceof SeekBar || focused instanceof CheckBox
                    || focused instanceof EditText;
            switch (e.getKeyCode()) {
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    if (!controlFocused) { stepUnit(fwd); return true; }
                    break;
                case KeyEvent.KEYCODE_PAGE_DOWN:
                    stepUnit(fwd); return true;
                case KeyEvent.KEYCODE_DPAD_LEFT:
                    if (!controlFocused) { stepUnit(back); return true; }
                    break;
                case KeyEvent.KEYCODE_PAGE_UP:
                    stepUnit(back); return true;
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                    if (!ttsChunks.isEmpty()) {
                        if (ttsPlaying) pauseTts(); else resumeTts();
                        return true;
                    }
                    break;
                case KeyEvent.KEYCODE_VOLUME_DOWN:
                    if (prefs.getBoolean("volumeKeys", false)) { stepUnit(fwd); return true; }
                    break;
                case KeyEvent.KEYCODE_VOLUME_UP:
                    if (prefs.getBoolean("volumeKeys", false)) { stepUnit(back); return true; }
                    break;
                default: break;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    // Pantalla actual en dp: base para tablet/TV/plegable sin adivinar píxeles.
    private int screenWidthDp() {
        int w = getResources().getConfiguration().screenWidthDp;
        if (w > 0 && w != Configuration.SCREEN_WIDTH_DP_UNDEFINED) return w;
        return (int) (getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density);
    }
    private Boolean tvCache = null, lowRamCache = null;
    private boolean isTv() {
        if (tvCache != null) return tvCache;
        UiModeManager ui = (UiModeManager) getSystemService(UI_MODE_SERVICE);
        tvCache = (ui != null && ui.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION)
                || (getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK)
                == Configuration.UI_MODE_TYPE_TELEVISION;
        return tvCache;
    }
    private boolean lowRam() {
        if (lowRamCache != null) return lowRamCache;
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        lowRamCache = am != null && am.isLowRamDevice();
        return lowRamCache;
    }
    // Columna de lectura cómoda: en tablet/TV el texto no se estira de borde
    // a borde; el sobrante se reparte como margen lateral.
    private int readerSidePaddingPx() {
        int margin = dp(rInt("margin", 22));
        int extraDp = Math.max(0, (screenWidthDp() - 760) / 2);
        return margin + dp(extraDp);
    }
    private String appVersion() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (Exception e) { return "1.4.7"; }
    }
    // String.join es API 26; esto mantiene Android 7 (API 24) sin desugar extra.
    private static String joinParts(List<String> parts, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(parts.get(i));
        }
        return sb.toString();
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        // El sistema pide memoria: suelta cachés antes de que mate la app.
        if (level >= TRIM_MEMORY_MODERATE) {
            coverCache.evictAll();
            pageCache.evictAll();
            richCache = null; richCacheKey = "";
        } else if (level >= TRIM_MEMORY_RUNNING_LOW) {
            coverCache.trimToSize(coverCache.maxSize() / 2);
            pageCache.trimToSize(pageCache.maxSize() / 2);
        }
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("tulibroflow", MODE_PRIVATE);
        gridMode = prefs.getBoolean("grid", false);
        sortMode = prefs.getInt("sort", 0);
        loadData();
        // La voz (TTS) se inicia solo cuando se usa: arranque más rápido
        // y menos batería si Brandon solo viene a leer en silencio.
        showLibrary();
        if (prefs.getBoolean("autoScan", true)) handler.postDelayed(() -> scanLibrary(false), 600);
        Intent in = getIntent();
        if (in != null && Intent.ACTION_VIEW.equals(in.getAction()) && in.getData() != null) {
            importUris(Collections.singletonList(in.getData()), true);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (current != null && readerStatusLabel != null) {
            handler.removeCallbacks(readerStatusTick);
            handler.post(readerStatusTick);
        }
        if (scanAfterPermission && hasScanAccess()) {
            scanAfterPermission = false;
            handler.postDelayed(() -> scanLibrary(true), 400);
        }
    }

    @Override protected void onPause() {
        super.onPause();
        // En segundo plano nada debe seguir gastando: ni el reloj del
        // lector, ni el desplazamiento automático, ni guardados tardíos.
        handler.removeCallbacks(readerStatusTick);
        handler.removeCallbacks(pendingReaderSave);
        stopAutoScroll();
        saveReaderPosition();
        // Al pasar a segundo plano el guardado se vacía ya, en síncrono:
        // si el sistema mata el proceso, nada queda en la cola.
        flushSaveData();
    }

    private Runnable pendingConfigRefresh;
    @Override public void onConfigurationChanged(Configuration newConfig) {
        // Plegables y rotación: conserva la posición por proporción, no por píxeles.
        double ratio = current != null ? current.unitRatio : 0;
        if (current != null && !isPageFormat(current)) {
            saveReaderPosition();
            ratio = current.unitRatio;
        }
        // Biblioteca: recuerda cuánto se había bajado para no volver arriba al girar.
        double libraryRatio = 0;
        View content = findViewById(android.R.id.content);
        if (current == null && content instanceof android.view.ViewGroup) {
            ScrollView sv = findScroll((android.view.ViewGroup) content);
            if (sv != null && sv.getChildCount() > 0) {
                int max = sv.getChildAt(0).getHeight() - sv.getHeight();
                if (max > 0) libraryRatio = Math.max(0, Math.min(1, (double) sv.getScrollY() / max));
            }
        }
        super.onConfigurationChanged(newConfig);
        final double ratioF = ratio;
        final double libraryRatioF = libraryRatio;
        // Girar/desplegar dispara varios cambios seguidos: un solo redibujo.
        if (pendingConfigRefresh != null) handler.removeCallbacks(pendingConfigRefresh);
        pendingConfigRefresh = () -> {
            if (current != null) { showReader(); if (!isPageFormat(current)) renderUnit(ratioF); }
            else {
                showLibrary();
                if (libraryRatioF > 0) handler.postDelayed(() -> {
                    View c = findViewById(android.R.id.content);
                    if (c instanceof android.view.ViewGroup) {
                        ScrollView sv = findScroll((android.view.ViewGroup) c);
                        if (sv != null && sv.getChildCount() > 0) {
                            int max = sv.getChildAt(0).getHeight() - sv.getHeight();
                            if (max > 0) sv.scrollTo(0, (int) Math.round(max * libraryRatioF));
                        }
                    }
                }, 60);
            }
        };
        handler.postDelayed(pendingConfigRefresh, 90);
    }
    private ScrollView findScroll(android.view.ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof ScrollView && !(child instanceof HorizontalScrollView)) return (ScrollView) child;
            if (child instanceof android.view.ViewGroup) {
                ScrollView found = findScroll((android.view.ViewGroup) child);
                if (found != null) return found;
            }
        }
        return null;
    }

    @Override protected void onDestroy() {
        destruida = true;
        // Nada pendiente debe dispararse sobre una pantalla ya cerrada:
        // escaneo, búsqueda, guardado, temporizador TTS ni redibujo.
        handler.removeCallbacksAndMessages(null);
        dlgCerrando = 0; dlgCola.clear();
        if (currentToast != null) { currentToast.cancel(); currentToast = null; }
        flushSaveData();
        saveExecutor.shutdown();
        coverExecutor.shutdownNow();
        pageExecutor.shutdownNow();
        stopAutoScroll();
        stopTtsCenter();
        if (mediaSession != null) { mediaSession.setActive(false); mediaSession.release(); }
        if (tts != null) { tts.stop(); tts.shutdown(); }
        closePdf();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (current != null) { exitReader(); }
        else super.onBackPressed();
    }

    // ---------- Datos ----------
    private File booksDir() { File d = new File(getFilesDir(), "books"); if (!d.exists()) d.mkdirs(); return d; }
    private File coversDir() { File d = new File(getFilesDir(), "covers"); if (!d.exists()) d.mkdirs(); return d; }
    private File bookFile(Book b) {
        if (b.sourcePath != null && !b.sourcePath.isEmpty()) {
            File src = new File(b.sourcePath);
            if (src.exists()) return src;
        }
        return new File(booksDir(), b.fileName);
    }

    private void loadData() {
        books.clear(); bookmarks.clear(); highlights.clear();
        // Cada archivo por separado: si uno se daña, los demás cargan igual
        // y se intenta recuperar desde la copia .bak del guardado anterior.
        for (Object[] item : new Object[][]{
                {"library.json", 0}, {"bookmarks.json", 1}, {"highlights.json", 2}}) {
            String name = (String) item[0];
            int kind = (Integer) item[1];
            JSONArray a = readJsonArray(new File(getFilesDir(), name));
            if (a == null) continue;
            for (int i = 0; i < a.length(); i++) {
                try {
                    JSONObject o = a.getJSONObject(i);
                    if (kind == 0) books.add(Book.fromJson(o));
                    else if (kind == 1) bookmarks.add(Bookmark.fromJson(o));
                    else highlights.add(Highlight.fromJson(o));
                } catch (Exception ignored) { /* una entrada mala no tumba la biblioteca */ }
            }
        }
    }

    private JSONArray readJsonArray(File f) {
        if (!f.exists()) return null;
        try {
            return new JSONArray(readTextFile(f));
        } catch (Exception corrupt) {
            // Conserva el archivo dañado (nunca se borra en silencio) y
            // recupera la copia anterior si existe.
            try {
                File keep = new File(f.getParentFile(),
                        f.getName() + ".corrupto-" + System.currentTimeMillis());
                copyFile(f, keep);
            } catch (Exception ignored) { }
            File bak = new File(f.getParentFile(), f.getName() + ".bak");
            if (bak.exists()) {
                try { return new JSONArray(readTextFile(bak)); }
                catch (Exception ignored) { }
            }
            return null;
        }
    }

    private void copyFile(File from, File to) throws Exception {
        try (InputStream in = new FileInputStream(from);
             OutputStream out = new FileOutputStream(to)) {
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }

    private void saveData() {
        try {
            JSONArray a = new JSONArray();
            for (Book b : books) a.put(b.toJson());
            JSONArray m = new JSONArray();
            for (Bookmark b : bookmarks) m.put(b.toJson());
            JSONArray ha = new JSONArray();
            for (Highlight h : highlights) ha.put(h.toJson());
            String libJson = a.toString(), bmJson = m.toString(), hlJson = ha.toString();
            // onPause + guardado del lector llaman seguido: si el contenido
            // es el mismo, no se reescriben los JSON ni se toca el widget.
            String signature = libJson.hashCode() + ":" + libJson.length()
                    + ":" + bmJson.hashCode() + ":" + bmJson.length()
                    + ":" + hlJson.hashCode() + ":" + hlJson.length();
            if (signature.equals(lastSaveSignature)) return;
            lastSaveSignature = signature;
            Book cont = null;
            for (Book b : books) if (b.lastRead > 0 && !b.finished && (cont == null || b.lastRead > cont.lastRead)) cont = b;
            String widgetCover = "";
            if (cont != null && cont.coverName != null && !cont.coverName.isEmpty()) {
                File cf = new File(coversDir(), cont.coverName);
                if (cf.exists()) widgetCover = cf.getAbsolutePath();
            }
            String[] job = {libJson, bmJson, hlJson,
                    cont == null ? "Toca para abrir tu biblioteca" : cont.title,
                    cont == null ? "" : cont.author, widgetCover,
                    cont == null ? "" : cont.id,
                    String.valueOf(cont == null ? 0 : (int) Math.round(cont.progress * 100))};
            synchronized (saveLock) {
                pendingSave = job; // solo importa el estado más nuevo
                if (saveWriting) return;
                saveWriting = true;
            }
            try {
                saveExecutor.execute(this::drainSaves);
            } catch (Exception rejected) {
                // Executor ya cerrado (destruyendo): escribe en el acto.
                synchronized (saveLock) { saveWriting = false; }
                flushSaveData();
            }
        } catch (Exception ignored) { }
    }

    private void drainSaves() {
        while (true) {
            synchronized (saveLock) {
                String[] job = pendingSave;
                pendingSave = null;
                if (job == null) { saveWriting = false; return; }
                try { writeSave(job); } catch (Exception ignored) { }
            }
        }
    }

    /** Vacía el guardado pendiente ahora mismo (pausa/cierre de la app). */
    private void flushSaveData() {
        saveData();
        synchronized (saveLock) {
            String[] job = pendingSave;
            pendingSave = null;
            if (job != null) {
                try { writeSave(job); } catch (Exception ignored) { }
            }
        }
    }

    private void writeSave(String[] job) throws Exception {
        writeTextFile(new File(getFilesDir(), "library.json"), job[0]);
        writeTextFile(new File(getFilesDir(), "bookmarks.json"), job[1]);
        writeTextFile(new File(getFilesDir(), "highlights.json"), job[2]);
        prefs.edit().putString("widgetTitle", job[3])
            .putString("widgetAuthor", job[4])
            .putString("widgetCover", job[5])
            .putString("widgetBookId", job[6])
            .putLong("widgetUpdated", System.currentTimeMillis())
            .putInt("widgetProgress", Integer.parseInt(job[7])).apply();
        try { ContinueWidget.updateAll(this); } catch (Exception ignored) { }
    }

    private String readTextFile(File f) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
        return out.toString("UTF-8");
    }
    // Guardado atómico: escribe en .tmp y renombra; si la app se cierra a
    // mitad, el archivo anterior queda intacto. Los .json conservan .bak.
    private void writeTextFile(File f, String s) throws Exception {
        File tmp = new File(f.getParentFile(), f.getName() + ".tmp");
        try (OutputStream out = new FileOutputStream(tmp)) {
            out.write(s.getBytes(StandardCharsets.UTF_8));
            out.flush();
        }
        if (f.getName().endsWith(".json") && f.exists()) {
            try { copyFile(f, new File(f.getParentFile(), f.getName() + ".bak")); }
            catch (Exception ignored) { }
        }
        if (!tmp.renameTo(f)) {
            // Algunos sistemas no renombran sobre un archivo existente.
            try (OutputStream out = new FileOutputStream(f)) {
                out.write(s.getBytes(StandardCharsets.UTF_8));
            }
            tmp.delete();
        }
    }

    // ---------- Utilidades UI ----------
    private int dp(int v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }

    private GradientDrawable roundedStroke(int color, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable g = rounded(color, radiusDp);
        g.setStroke(Math.max(1, dp(strokeDp)), strokeColor);
        return g;
    }
    // Fondo con foco visible: en TV/teclado se ve qué tarjeta está elegida.
    private StateListDrawable focusableBackground(Theme t, int color, int radiusDp) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused},
                roundedStroke(color, radiusDp, t.accent, 3));
        states.addState(new int[]{android.R.attr.state_pressed},
                roundedStroke(blend(color, t.accent, 0.22f), radiusDp, t.accent, 2));
        states.addState(new int[]{}, rounded(color, radiusDp));
        return states;
    }
    private void makeFocusable(View v) {
        v.setFocusable(true);
        v.setFocusableInTouchMode(false);
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        // Material 3 expresivo: esquinas más redondeadas; E-Ink: borde negro nítido.
        // Personalización: 0 recto, 1 suave, 2 muy redondeado.
        int cardStyle = prefs == null ? 1 : prefs.getInt("cardRadius", 1);
        int radius = eink() ? Math.min(radiusDp, 6)
                : cardStyle == 0 ? Math.min(radiusDp, 6)
                : cardStyle == 2 ? Math.max(radiusDp, 26) : Math.max(radiusDp, 16);
        g.setCornerRadius(dp(radius));
        if (eink()) g.setStroke(Math.max(1, dp(1)), Color.BLACK);
        return g;
    }

    private TextView tv(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        t.setLineSpacing(dp(2), 1.12f);
        t.setIncludeFontPadding(false);
        if (Build.VERSION.SDK_INT >= 23) t.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_BALANCED);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button btn(String s, int bg, int fg) {
        Button b = new Button(this);
        b.setText(s); b.setTextColor(fg); b.setAllCaps(false);
        b.setBackground(focusableBackground(theme(), bg, 20));
        b.setPadding(dp(16), dp(10), dp(16), dp(10));
        b.setMinHeight(dp(48));
        b.setMinWidth(dp(48));
        b.setMaxLines(2);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setGravity(Gravity.CENTER);
        b.setIncludeFontPadding(false);
        b.setFocusable(true);
        if (eink()) b.setStateListAnimator(null); // E-Ink: sin animación de elevación
        b.setLineSpacing(dp(1), 1.08f);
        b.setTextSize(15);
        if (!eink()) {
            int ripple = Color.argb(48, Color.red(fg), Color.green(fg), Color.blue(fg));
            b.setForeground(new RippleDrawable(ColorStateList.valueOf(ripple), null, rounded(bg, 20)));
        }
        return b;
    }

    private boolean darkTheme(Theme t) {
        return (0.299 * Color.red(t.bg) + 0.587 * Color.green(t.bg) + 0.114 * Color.blue(t.bg)) <= 150;
    }
    private int dialogThemeRes() {
        if (prefs == null) return R.style.DialogLight;
        if (eink()) return R.style.DialogEink;
        return darkTheme(theme()) ? R.style.DialogDark : R.style.DialogLight;
    }

    // ---------- Compuerta de diálogos ----------
    // Antes cada diálogo abría el siguiente dentro del mismo toque, con el
    // anterior aún cerrándose, y un doble toque rápido podía disparar la
    // acción dos veces o abrir dos diálogos encimados; un resultado tardío
    // (hilo de fondo) también podía intentar abrir sobre pantalla muerta.
    // Ahora: una sola acción por diálogo, encadenada a que el cierre
    // termine, aperturas en cola mientras otro se cierra y guardia de
    // actividad destruida. Aplica a los 57 sitios vía dlg().
    private int dlgCerrando = 0;
    private final ArrayDeque<Runnable> dlgCola = new ArrayDeque<>();

    private DlgBuilder dlg() { return new DlgBuilder(); }

    private void dlgEmpiezaCierre(Runnable accion) {
        dlgCerrando++;
        if (accion != null) dlgCola.addLast(accion);
        handler.postDelayed(() -> {
            if (dlgCerrando > 0) dlgCerrando--;
            if (dlgCerrando > 0) return;
            java.util.List<Runnable> listas = new ArrayList<>(dlgCola);
            dlgCola.clear();
            for (Runnable r : listas) if (!destruida && !isFinishing()) r.run();
        }, 180);
    }

    private class DlgBuilder extends AlertDialog.Builder {
        private boolean accionDisparada = false;
        private boolean cierreNotificado = false;
        private android.content.DialogInterface.OnDismissListener extraDismiss;

        DlgBuilder() { super(MainActivity.this, dialogThemeRes()); }

        @Override public DlgBuilder setOnDismissListener(
                android.content.DialogInterface.OnDismissListener listener) {
            extraDismiss = listener; return this;
        }
        // La cadena conserva el tipo propio: si setTitle devolviera
        // AlertDialog.Builder, el .show() final perdería la compuerta.
        @Override public DlgBuilder setTitle(CharSequence title) { super.setTitle(title); return this; }
        @Override public DlgBuilder setMessage(CharSequence message) { super.setMessage(message); return this; }
        @Override public DlgBuilder setView(View view) { super.setView(view); return this; }

        private android.content.DialogInterface.OnClickListener envolver(
                android.content.DialogInterface.OnClickListener listener) {
            return (d, which) -> {
                if (accionDisparada) return;
                accionDisparada = true;
                if (!cierreNotificado) {
                    cierreNotificado = true;
                    dlgEmpiezaCierre(listener == null ? null : () -> listener.onClick(d, which));
                }
            };
        }
        @Override public DlgBuilder setPositiveButton(CharSequence text,
                android.content.DialogInterface.OnClickListener listener) {
            super.setPositiveButton(text, envolver(listener)); return this;
        }
        @Override public DlgBuilder setNegativeButton(CharSequence text,
                android.content.DialogInterface.OnClickListener listener) {
            super.setNegativeButton(text, envolver(listener)); return this;
        }
        @Override public DlgBuilder setNeutralButton(CharSequence text,
                android.content.DialogInterface.OnClickListener listener) {
            super.setNeutralButton(text, envolver(listener)); return this;
        }
        @Override public DlgBuilder setItems(CharSequence[] items,
                android.content.DialogInterface.OnClickListener listener) {
            super.setItems(items, envolver(listener)); return this;
        }
        @Override public AlertDialog create() {
            AlertDialog d = super.create();
            d.setOnDismissListener(di -> {
                if (!cierreNotificado) {
                    cierreNotificado = true;
                    dlgEmpiezaCierre(null);
                }
                if (extraDismiss != null) extraDismiss.onDismiss(di);
            });
            return d;
        }
        @Override public AlertDialog show() {
            AlertDialog d = create();
            Runnable abrir = () -> {
                if (destruida || isFinishing() || isDestroyed()) return;
                try { d.show(); } catch (Exception ignored) { }
            };
            if (dlgCerrando > 0) dlgCola.addLast(abrir); else abrir.run();
            return d;
        }
    }
    private EditText input() {
        Theme t = theme();
        EditText e = new EditText(this);
        e.setTextColor(t.text);
        e.setHintTextColor(t.muted);
        e.setTextSize(16);
        e.setLineSpacing(dp(2), 1.12f);
        e.setMinHeight(dp(52));
        e.setIncludeFontPadding(false);
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        e.setBackground(rounded(t.surface, 12));
        return e;
    }
    private CheckBox check() {
        Theme t = theme();
        CheckBox c = new CheckBox(this);
        c.setTextColor(t.text);
        c.setTextSize(15);
        c.setLineSpacing(dp(2), 1.12f);
        c.setMinHeight(dp(48));
        c.setMinWidth(dp(48));
        c.setIncludeFontPadding(false);
        c.setPadding(dp(8), dp(8), dp(8), dp(8));
        return c;
    }
    private SeekBar seek() {
        SeekBar s = new SeekBar(this);
        // setMinimum* (API 1), no setMin* de ProgressBar (API 29): con el
        // otro, abrir el lector/Ajustes cerraba la app en Android 8-9.
        s.setMinimumHeight(dp(48));
        s.setMinimumWidth(dp(48));
        if (eink()) { s.setProgressTintList(ColorStateList.valueOf(Color.BLACK)); s.setThumbTintList(ColorStateList.valueOf(Color.BLACK)); }
        s.setPadding(dp(16), dp(12), dp(16), dp(12));
        return s;
    }
    // Normalizar (quitar acentos) es caro: se hace una vez por libro y se
    // reusa en cada tecla de búsqueda; si editas título/autor/etc., la
    // clave cambia y se recalcula solo ese libro.
    private String searchText(Book b) {
        int key = (b.title + "\n" + b.author + "\n" + b.collection
                + "\n" + b.tags + "\n" + b.series).hashCode();
        if (b.searchCache == null || b.searchCacheKey != key) {
            b.searchCacheKey = key;
            b.searchCache = norm(b.title) + "\n" + norm(b.author) + "\n"
                    + norm(b.collection) + "\n" + norm(b.tags) + "\n" + norm(b.series);
        }
        return b.searchCache;
    }
    private String norm(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }
    private int gridColumns() {
        int cols = Math.max(2, Math.min(4, prefs.getInt("gridCols", 3)));
        // Por ancho real: teléfono 2-4, tablet/plegable abierto más,
        // TV hasta 10. La preferencia del usuario sigue siendo la base.
        int w = screenWidthDp();
        if (w >= 1280) cols += 6;
        else if (w >= 960) cols += 4;
        else if (w >= 720) cols += 3;
        else if (w >= 600) cols += 2;
        else if (getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE) cols += 2;
        return Math.max(2, Math.min(10, cols));
    }

    private LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    private LinearLayout.LayoutParams lpWrap() { return lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT); }
    private LinearLayout.LayoutParams lpMatch() { return lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT); }

    private Toast currentToast;
    private void toast(String s) {
        // Un hilo que termina tras cerrar no debe avisar sobre pantalla muerta.
        if (destruida || isFinishing()) return;
        // Un aviso nuevo reemplaza al anterior: sin cola de mensajes viejos.
        if (currentToast != null) currentToast.cancel();
        currentToast = Toast.makeText(this, s, Toast.LENGTH_LONG);
        currentToast.show();
    }

    /**
     * Con targetSdk 35 Android dibuja de borde a borde: sin esto la barra
     * superior queda bajo la barra de estado/cámara y las opciones del
     * lector quedan tapadas por la barra de navegación/gestos.
     * Suma los insets del sistema al padding base de la raíz; en pantalla
     * completa los insets bajan a cero y se aprovecha toda la pantalla.
     */
    private void applySystemInsets(View root) {
        final int baseL = root.getPaddingLeft();
        final int baseT = root.getPaddingTop();
        final int baseR = root.getPaddingRight();
        final int baseB = root.getPaddingBottom();
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int l, t, r, b;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
                l = bars.left; t = bars.top; r = bars.right; b = Math.max(bars.bottom, ime.bottom);
            } else {
                l = insets.getSystemWindowInsetLeft();
                t = insets.getSystemWindowInsetTop();
                r = insets.getSystemWindowInsetRight();
                b = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(baseL + l, baseT + t, baseR + r, baseB + b);
            return insets;
        });
        root.requestApplyInsets();
    }

    private void applyWindow(Theme t) {
        getWindow().setStatusBarColor(eink() ? Color.WHITE : t.accent);
        getWindow().setNavigationBarColor(t.bg);
        int flags = getWindow().getDecorView().getSystemUiVisibility();
        boolean lightBg = (0.299 * Color.red(t.bg) + 0.587 * Color.green(t.bg) + 0.114 * Color.blue(t.bg)) > 170;
        boolean lightAccent = (0.299 * Color.red(t.accent) + 0.587 * Color.green(t.accent) + 0.114 * Color.blue(t.accent)) > 170;
        if (eink() || lightAccent) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= 26) {
            if (lightBg || eink()) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        if (Build.VERSION.SDK_INT >= 28)
            getWindow().setNavigationBarDividerColor(eink() ? Color.BLACK : Color.TRANSPARENT);
        getWindow().getDecorView().setSystemUiVisibility(flags);
        if (current != null && prefs.getBoolean("keepScreen", false))
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    // ---------- Biblioteca ----------
    private void showLibrary() {
        if (destruida) return;
        current = null;
        Theme t = theme();
        applyWindow(t);
        applyBrightness();
        exitFullscreen();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(t.bg);
        int sidePad = isTv() ? dp(40) : dp(16); // TV: lejos del borde (overscan)
        root.setPadding(sidePad, isTv() ? dp(28) : dp(14), sidePad, dp(10));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView appTitle = tv("📚 Tu Libro Flow", 27, t.text, true);
        appTitle.setMaxLines(2); appTitle.setEllipsize(TextUtils.TruncateAt.END);
        titles.addView(appTitle);
        int favCount = 0, readingCount = 0;
        int visibleCount = 0;
        for (Book bk : books) {
            if (bk.hidden) continue; // los privados no se cuentan a la vista
            visibleCount++;
            if (bk.favorite) favCount++;
            if (bk.lastRead > 0 && !bk.finished) readingCount++;
        }
        TextView subtitle = tv(visibleCount + " libros · " + readingCount + " en lectura · ★ " + favCount
                + (prefs.getBoolean("autoScan", true) ? " · escaneo automático" : ""), 13, t.muted, false);
        subtitle.setMaxLines(2); subtitle.setEllipsize(TextUtils.TruncateAt.END);
        titles.addView(subtitle);
        head.addView(titles, lp(0, LinearLayout.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) titles.getLayoutParams()).weight = 1;
        Button menu = btn("⋮", t.surface, t.text);
        menu.setContentDescription("Menú de la biblioteca: escanear, opciones, temas, estadísticas y respaldos");
        menu.setMinWidth(dp(52)); menu.setMinHeight(dp(52));
        menu.setOnClickListener(v -> libraryMenu(v));
        head.addView(menu, lpWrap());
        root.addView(head, lpMatch());

        // Continuar leyendo
        Book cont = null;
        for (Book b : books) if (!b.hidden && b.lastRead > 0 && !b.finished && (cont == null || b.lastRead > cont.lastRead)) cont = b;
        if (cont != null) {
            final Book cb = cont;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(16), dp(12), dp(16), dp(12));
            card.addView(tv("▶ Continuar leyendo", 13, t.onAccent, true));
            TextView contTitle = tv(cb.title, 18, t.onAccent, true);
            contTitle.setMaxLines(2); contTitle.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(contTitle);
            card.addView(tv(cb.format + " · " + Math.round(cb.progress * 100) + "% leído", 13, t.onAccent, false));
            card.setContentDescription("Continuar leyendo " + cb.title + ", "
                    + Math.round(cb.progress * 100) + " por ciento leído");
            card.setBackground(focusableBackground(t, t.accent, 16));
            makeFocusable(card);
            card.setOnClickListener(v -> openBook(cb));
            LinearLayout.LayoutParams cp = lpMatch(); cp.topMargin = dp(12);
            root.addView(card, cp);
        }

        if (scanning || !scanStatus.isEmpty() || (prefs.getBoolean("autoScan", true) && !hasScanAccess()
                && prefs.getString("scanTreeUri", "").isEmpty())) {
            LinearLayout scanCard = new LinearLayout(this);
            scanCard.setOrientation(LinearLayout.VERTICAL);
            scanCard.setBackground(rounded(t.surface, 16));
            scanCard.setPadding(dp(14), dp(11), dp(14), dp(11));
            scanCard.addView(tv(scanning ? "🔎 Escaneando tu teléfono en busca de libros…"
                    : !scanStatus.isEmpty() ? scanStatus
                    : "🔎 Escaneo automático listo: activa el acceso a archivos o elige una carpeta de libros una sola vez.", 14, t.text, true));
            if (!scanning && !hasScanAccess() && prefs.getString("scanTreeUri", "").isEmpty()) {
                LinearLayout scanBtns = new LinearLayout(this);
                scanBtns.setOrientation(LinearLayout.HORIZONTAL);
                Button allow = btn("Activar acceso", t.accent, t.onAccent);
                allow.setOnClickListener(v -> requestScanAccess());
                scanBtns.addView(allow, lp(0, LinearLayout.LayoutParams.WRAP_CONTENT));
                ((LinearLayout.LayoutParams) allow.getLayoutParams()).weight = 1;
                Button folder = btn("Elegir carpeta", t.bg, t.text);
                folder.setOnClickListener(v -> pickScanFolder());
                LinearLayout.LayoutParams fbp = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT);
                fbp.weight = 1; fbp.leftMargin = dp(8);
                scanBtns.addView(folder, fbp);
                LinearLayout.LayoutParams sbp = lpMatch(); sbp.topMargin = dp(8);
                scanCard.addView(scanBtns, sbp);
            }
            LinearLayout.LayoutParams scp = lpMatch(); scp.topMargin = dp(12);
            root.addView(scanCard, scp);
        }

        EditText search = input();
        search.setHint("Buscar por título o autor…");
        search.setText(query);
        search.setTextColor(t.text); search.setHintTextColor(t.muted);
        search.setBackground(rounded(t.surface, 12));
        search.setPadding(dp(14), dp(10), dp(14), dp(10));
        search.setSingleLine(true);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.setContentDescription("Buscar en la biblioteca por título, autor, colección, etiqueta o serie");
        LinearLayout.LayoutParams sp = lpMatch(); sp.topMargin = dp(12);
        root.addView(search, sp);

        HorizontalScrollView chipsScroll = new HorizontalScrollView(this);
        chipsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        java.util.LinkedHashSet<String> fset = new java.util.LinkedHashSet<>(java.util.Arrays.asList("Todos", "★ Favoritos", "Quiero leer", "Leyendo", "Pausados", "EPUB", "PDF", "TXT", "Cómics", "DOCX", "MOBI", "Terminados", "⚡ Sin terminar", "⚡ Sin empezar", "⚡ Terminados"));
        boolean anyHidden = false;
        for (Book bk : books) {
            if (bk.hidden) anyHidden = true;
            if (!bk.hidden && !bk.collection.isEmpty()) fset.add("📁 " + bk.collection);
            if (!bk.hidden && !bk.tags.isEmpty())
                for (String tg : bk.tags.split(",")) if (!tg.trim().isEmpty()) fset.add("🏷 " + tg.trim());
        }
        if (anyHidden) fset.add("🔒 Privados");
        String[] filters = fset.toArray(new String[0]);
        for (String f : filters) {
            boolean sel = filter.equals(f);
            Button c = btn(f, sel ? t.accent : t.surface, sel ? t.onAccent : t.text);
            c.setSelected(sel);
            c.setContentDescription("Filtro " + f + (sel ? ", seleccionado" : ""));
            c.setOnClickListener(v -> {
                if (f.equals("🔒 Privados") && !privateUnlocked) {
                    unlockPrivate(() -> { filter = f; showLibrary(); });
                } else { filter = f; showLibrary(); }
            });
            LinearLayout.LayoutParams cpl = lpWrap(); cpl.rightMargin = dp(8); cpl.topMargin = dp(10);
            chips.addView(c, cpl);
        }
        chipsScroll.addView(chips);
        root.addView(chipsScroll, lpMatch());

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button imp = btn("＋ Importar libros", t.accent, t.onAccent);
        imp.setOnClickListener(v -> pickBooks());
        actions.addView(imp, lpWrap());
        Button scanBtn = btn(scanning ? "🔎 Escaneando…" : "🔎 Escanear", t.surface, t.text);
        scanBtn.setOnClickListener(v -> scanLibrary(true));
        LinearLayout.LayoutParams sb2 = lpWrap(); sb2.leftMargin = dp(8);
        actions.addView(scanBtn, sb2);
        Button viewBtn = btn(styleName(prefs.getInt("libraryStyle", 0)), t.surface, t.text);
        viewBtn.setOnClickListener(v -> {
            int next = (prefs.getInt("libraryStyle", 0) + 1) % 4;
            prefs.edit().putInt("libraryStyle", next).putBoolean("grid", next == 1).apply();
            showLibrary();
        });
        LinearLayout.LayoutParams vp = lpWrap(); vp.leftMargin = dp(8);
        actions.addView(viewBtn, vp);
        Button optBtn = btn("⚙ Opciones", t.surface, t.text);
        optBtn.setOnClickListener(v -> libraryOptions());
        LinearLayout.LayoutParams op = lpWrap(); op.leftMargin = dp(8);
        actions.addView(optBtn, op);
        // Fila deslizable: con letra grande ningún botón queda cortado
        // fuera de la pantalla (antes «⚙ Opciones» podía quedar tapado).
        HorizontalScrollView actionsScroll = new HorizontalScrollView(this);
        actionsScroll.setHorizontalScrollBarEnabled(false);
        actionsScroll.addView(actions);
        LinearLayout.LayoutParams ap = lpMatch(); ap.topMargin = dp(10);
        root.addView(actionsScroll, ap);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        if (eink()) scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(12), 0, dp(24));
        scroll.addView(list);
        root.addView(scroll, lp(LinearLayout.LayoutParams.MATCH_PARENT, 0));
        ((LinearLayout.LayoutParams) scroll.getLayoutParams()).weight = 1;

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                query = s.toString();
                // Espera a que deje de escribir: redibujar portadas en cada
                // tecla hacía lenta la búsqueda con bibliotecas grandes.
                if (pendingSearch != null) handler.removeCallbacks(pendingSearch);
                pendingSearch = () -> fillBookList(list, t);
                handler.postDelayed(pendingSearch, 180);
            }
            public void afterTextChanged(Editable s) { }
        });
        fillBookList(list, t);
        applySystemInsets(root);
        setContentView(root);
    }

    private List<Book> visibleBooks() {
        List<Book> out = new ArrayList<>();
        String q = norm(query.trim());
        for (Book b : books) {
            if (b.hidden && !(privateUnlocked && filter.equals("🔒 Privados"))) continue;
            if (filter.equals("🔒 Privados") && !b.hidden) continue;
            if (filter.equals("★ Favoritos") && !b.favorite) continue;
            if (filter.equals("Terminados") && !b.finished && !b.status.equals("Terminado")) continue;
            if (filter.equals("Quiero leer") && !b.status.equals("Quiero leer")) continue;
            if (filter.equals("Pausados") && !b.status.equals("Pausado")) continue;
            if (filter.equals("Leyendo") && !(b.status.equals("Leyendo")
                    || (b.status.isEmpty() && b.lastRead > 0 && !b.finished))) continue;
            if (filter.equals("Cómics") && !(b.format.equals("CBZ") || b.format.equals("CBR"))) continue;
            if ((filter.equals("EPUB") || filter.equals("PDF") || filter.equals("TXT")
                    || filter.equals("DOCX") || filter.equals("MOBI"))
                    && !b.format.equals(filter)) continue;
            if (filter.startsWith("📁 ") && !b.collection.equals(filter.substring(3))) continue;
            if (filter.startsWith("🏷 ") && !(" " + b.tags.replace(",", " ") + " ")
                    .contains(" " + filter.substring(3) + " ")) continue;
            if (filter.equals("⚡ Sin terminar") && (b.finished || b.progress <= 0.01)) continue;
            if (filter.equals("⚡ Sin empezar") && b.progress > 0.01) continue;
            if (filter.equals("⚡ Terminados") && !b.finished) continue;
            if (!q.isEmpty() && !searchText(b).contains(q)) continue;
            out.add(b);
        }
        Comparator<Book> cmp;
        switch (sortMode) {
            case 1: cmp = Comparator.comparing((Book b) -> b.title.toLowerCase(Locale.ROOT)); break;
            case 2: cmp = Comparator.comparing((Book b) -> b.author.toLowerCase(Locale.ROOT)); break;
            case 3: cmp = (a, b) -> Double.compare(b.progress, a.progress); break;
            case 4: cmp = (a, b) -> Long.compare(b.size, a.size); break;
            case 5: cmp = (a, b) -> Long.compare(b.added, a.added); break;
            default: cmp = (a, b) -> Long.compare(Math.max(b.lastRead, b.added), Math.max(a.lastRead, a.added));
        }
        out.sort(cmp);
        return out;
    }

    private void addMoreButton(LinearLayout list, Theme t, int total, int shown) {
        if (shown >= total) return;
        Button more = btn("Mostrar más libros (quedan " + (total - shown) + " de " + total + ")",
                t.surface, t.text);
        more.setOnClickListener(v -> { libraryLimit += 48; fillBookList(list, t); });
        LinearLayout.LayoutParams mp = lpMatch(); mp.topMargin = dp(12);
        list.addView(more, mp);
    }

    private void fillBookList(LinearLayout list, Theme t) {
        list.removeAllViews();
        libraryGeneration++; // portadas de la lista anterior ya no se decodifican
        List<Book> vis = visibleBooks();
        // Paginación: dibujar cientos de tarjetas de golpe congela la
        // biblioteca y encola cientos de portadas. Se dibujan 48 y el
        // resto entra con «Mostrar más» (buscar/filtrar reinicia el conteo).
        String signature = filter + "|" + query + "|" + prefs.getInt("libraryStyle", 0)
                + "|" + sortMode + "|" + books.size() + "|" + privateUnlocked
                + "|" + gridColumns() + "|" + eink();
        if (!signature.equals(librarySignature)) {
            librarySignature = signature;
            libraryLimit = 48;
        }
        List<Book> page = vis.size() > libraryLimit
                ? new ArrayList<>(vis.subList(0, libraryLimit)) : vis;
        if (vis.isEmpty()) {
            TextView empty = tv(books.isEmpty()
                    ? "Tu biblioteca está vacía.\n\nToca «🔎 Escanear» para buscar EPUB, PDF, TXT, CBZ/CBR, DOCX, ODT, RTF y MOBI en tu teléfono, o «＋ Importar libros» para elegirlos manualmente."
                    : "Ningún libro coincide con el filtro o la búsqueda.", 16, t.muted, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(40), dp(20), dp(20));
            list.addView(empty, lpMatch());
            if (books.isEmpty()) {
                Button sample = btn("Crear libro de ejemplo", t.surface, t.text);
                sample.setOnClickListener(v -> createSampleBook());
                list.addView(sample, lpMatch());
            } else {
                Button clear = btn("Limpiar búsqueda y ver todos", t.surface, t.text);
                clear.setOnClickListener(v -> { query = ""; filter = "Todos"; showLibrary(); });
                list.addView(clear, lpMatch());
            }
            return;
        }
        int style = prefs.getInt("libraryStyle", 0);
        if (style == 0 && query.trim().isEmpty() && filter.equals("Todos")) {
            addShelf(list, t, "▶ Seguir leyendo", shelfBooks(0));
            addShelf(list, t, "★ Favoritos", shelfBooks(1));
            addShelf(list, t, "🆕 Recientes", shelfBooks(2));
            // Agrupar en una sola pasada: antes cada colección/autor/serie
            // volvía a recorrer toda la biblioteca (lento con muchos libros).
            java.util.LinkedHashMap<String, List<Book>> byCol = new java.util.LinkedHashMap<>();
            java.util.LinkedHashMap<String, List<Book>> byAuthor = new java.util.LinkedHashMap<>();
            java.util.LinkedHashMap<String, List<Book>> bySeries = new java.util.LinkedHashMap<>();
            for (Book b : vis) {
                if (!b.collection.isEmpty())
                    byCol.computeIfAbsent(b.collection, k -> new ArrayList<>()).add(b);
                if (!b.author.isEmpty())
                    byAuthor.computeIfAbsent(b.author, k -> new ArrayList<>()).add(b);
                if (!b.series.isEmpty())
                    bySeries.computeIfAbsent(b.series, k -> new ArrayList<>()).add(b);
            }
            for (java.util.Map.Entry<String, List<Book>> e : byCol.entrySet())
                addShelf(list, t, "📁 " + e.getKey(), e.getValue());
            for (java.util.Map.Entry<String, List<Book>> e : byAuthor.entrySet())
                if (e.getValue().size() > 1) addShelf(list, t, "✍ " + e.getKey(), e.getValue());
            for (java.util.Map.Entry<String, List<Book>> e : bySeries.entrySet())
                addShelf(list, t, "📚 Serie: " + e.getKey(), e.getValue());
            list.addView(tv("📚 Todos tus libros", 19, t.text, true));
            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(gridColumns());
            for (Book b : page) grid.addView(bookGridCell(b, t));
            list.addView(grid, lpMatch());
            addMoreButton(list, t, vis.size(), page.size());
        } else if (style == 1) {
            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(gridColumns());
            for (Book b : page) grid.addView(bookGridCell(b, t));
            list.addView(grid, lpMatch());
            addMoreButton(list, t, vis.size(), page.size());
        } else if (style == 3) {
            for (Book b : page) list.addView(bookCompactRow(b, t));
            addMoreButton(list, t, vis.size(), page.size());
        } else {
            for (Book b : page) list.addView(bookRow(b, t));
            addMoreButton(list, t, vis.size(), page.size());
        }
    }

    private View coverView(Book b, Theme t, int wDp, int hDp) {
        FrameLayout frame = new FrameLayout(this);
        frame.setLayoutParams(lp(dp(wDp), dp(hDp)));
        frame.setContentDescription("Portada de " + b.title);
        int[] palette = eink() ? new int[]{0xFF000000, 0xFF333333, 0xFF555555}
                : new int[]{0xFFEA580C, 0xFF7C3AED, 0xFF0E7490, 0xFFB91C1C, 0xFF15803D, 0xFFB45309};
        int color = palette[Math.abs(b.title.hashCode()) % palette.length];
        TextView placeholder = tv((b.title.isEmpty() ? "📖" : b.title.substring(0, 1).toUpperCase(Locale.ROOT))
                + "\n" + (b.author.isEmpty() ? b.format : b.author),
                wDp < 55 ? 15 : wDp < 85 ? 20 : 26, Color.WHITE, true);
        placeholder.setGravity(Gravity.CENTER);
        placeholder.setMaxLines(3);
        placeholder.setEllipsize(TextUtils.TruncateAt.END);
        placeholder.setPadding(dp(6), dp(6), dp(6), dp(6));
        GradientDrawable grad = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{color, eink() ? 0xFF000000 : 0xFF1F2937});
        grad.setCornerRadius(dp(10));
        if (eink()) grad.setStroke(Math.max(1, dp(1)), Color.BLACK);
        placeholder.setBackground(grad);
        frame.addView(placeholder, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        if (b.coverName != null && !b.coverName.isEmpty()) {
            File cf = new File(coversDir(), b.coverName);
            if (cf.exists()) {
                String key = cf.getAbsolutePath() + "|" + cf.lastModified() + "|" + wDp + "x" + hDp
                        + (eink() ? "|eink" : "");
                frame.setTag(key);
                Bitmap cached = coverCache.get(key);
                if (cached != null) {
                    addCoverBitmap(frame, placeholder, cached, t);
                } else {
                    // Decodificar fuera de pantalla y solo si esta lista sigue
                    // viva: buscar rápido ya no encola portadas de listas viejas.
                    // Tamaño justo (1.25x el hueco, no 2x): 4 veces menos memoria.
                    final int gen = libraryGeneration;
                    coverExecutor.execute(() -> {
                        if (gen != libraryGeneration) return;
                        Bitmap bmp = decodeSampled(cf, dp(wDp) * 5 / 4, dp(hDp) * 5 / 4);
                        if (bmp == null) return;
                        coverCache.put(key, bmp);
                        handler.post(() -> {
                            if (key.equals(frame.getTag()) && frame.isAttachedToWindow())
                                addCoverBitmap(frame, placeholder, bmp, t);
                        });
                    });
                }
            }
        }
        if (!prefs.getBoolean("showFormat", true)) return frame;
        TextView badge = tv(b.format, 10, Color.WHITE, true);
        badge.setBackground(rounded(0xCC000000, 6));
        badge.setPadding(dp(5), dp(2), dp(5), dp(2));
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        bp.gravity = Gravity.BOTTOM | Gravity.START;
        bp.leftMargin = dp(4); bp.bottomMargin = dp(4);
        frame.addView(badge, bp);
        return frame;
    }

    private void addCoverBitmap(FrameLayout frame, View placeholder, Bitmap bmp, Theme t) {
        ImageView iv = new ImageView(this);
        iv.setImageBitmap(bmp);
        iv.setContentDescription(frame.getContentDescription());
        if (eink()) {
            ColorMatrix cm = new ColorMatrix(); cm.setSaturation(0);
            iv.setColorFilter(new ColorMatrixColorFilter(cm));
        }
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setBackground(rounded(t.surface, 10));
        frame.addView(iv, Math.min(1, frame.getChildCount()), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        placeholder.setVisibility(View.GONE);
    }

    private String bookDescription(Book b) {
        return b.title
                + (b.author.isEmpty() ? "" : ", de " + b.author)
                + ", " + b.format
                + (b.finished ? ", terminado" : ", " + Math.round(b.progress * 100) + " por ciento leído")
                + ". Toca para abrir; mantén presionado para opciones";
    }

    private View bookRow(Book b, Theme t) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackground(focusableBackground(t, t.surface, 16));
        makeFocusable(row);
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        row.addView(coverView(b, t, 62, 88));
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(14), 0, 0, 0);
        TextView title = tv((b.favorite ? "★ " : "") + b.title, 17, t.text, true);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(title);
        if (prefs.getBoolean("showAuthor", true) && !b.author.isEmpty()) info.addView(tv(b.author, 14, t.muted, false));
        String meta = b.format + " · " + humanSize(b.size)
                + (b.totalUnits > 0 ? " · " + b.totalUnits + (isPageFormat(b) ? " páginas" : " capítulos") : "");
        info.addView(tv(meta, 13, t.muted, false));
        if (!b.collection.isEmpty() || !b.tags.isEmpty())
            info.addView(tv((b.collection.isEmpty() ? "" : "📁 " + b.collection + "  ") + (b.tags.isEmpty() ? "" : "🏷 " + b.tags), 12, t.muted, false));
        if (prefs.getBoolean("showProgress", true))
            info.addView(tv(b.finished ? "✓ Terminado" : Math.round(b.progress * 100) + "% leído", 13, t.accent, true));
        if (prefs.getBoolean("showRating", true) && (b.rating > 0 || !statusLabel(b).isEmpty()))
            info.addView(tv((b.rating > 0 ? ratingStars(b) + "  " : "") + statusLabel(b), 12, t.muted, false));
        // Barra de progreso
        FrameLayout bar = new FrameLayout(this);
        bar.setBackground(rounded(t.bg, 4));
        View fill = new View(this);
        fill.setBackground(rounded(t.accent, 4));
        bar.post(() -> {
            int w = bar.getWidth();
            fill.setLayoutParams(new FrameLayout.LayoutParams(
                    Math.max(dp(4), (int) (w * Math.min(1, b.progress))), dp(6)));
        });
        bar.addView(fill, new FrameLayout.LayoutParams(dp(4), dp(6)));
        LinearLayout.LayoutParams barLp = lpMatch(); barLp.topMargin = dp(6);
        info.addView(bar, barLp);
        row.addView(info, lp(0, LinearLayout.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) info.getLayoutParams()).weight = 1;
        row.setContentDescription(bookDescription(b));
        row.setOnClickListener(v -> openBook(b));
        row.setOnLongClickListener(v -> { bookMenu(b); return true; });
        LinearLayout.LayoutParams rp = lpMatch(); rp.bottomMargin = dp(10);
        row.setLayoutParams(rp);
        return row;
    }

    private View bookGridCell(Book b, Theme t) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(dp(6), dp(6), dp(6), dp(12));
        int cols = gridColumns();
        int availW = getResources().getDisplayMetrics().widthPixels - dp(isTv() ? 80 : 32);
        int w = availW / cols - dp(12);
        cell.addView(coverView(b, t, w / Math.max(1, dp(1)), (int) (w * 1.42f) / Math.max(1, dp(1))));
        TextView title = tv((b.favorite ? "★ " : "") + b.title, 13, t.text, true);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END); title.setGravity(Gravity.CENTER);
        cell.addView(title);
        if (prefs.getBoolean("showRating", true) && b.rating > 0) cell.addView(tv(ratingStars(b), 11, t.accent, false));
        if (prefs.getBoolean("showProgress", true)) cell.addView(tv(Math.round(b.progress * 100) + "%", 12, t.accent, true));
        cell.setBackground(focusableBackground(t, t.bg, 14));
        makeFocusable(cell);
        cell.setContentDescription(bookDescription(b));
        cell.setOnClickListener(v -> openBook(b));
        cell.setOnLongClickListener(v -> { bookMenu(b); return true; });
        GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
        gp.width = availW / cols;
        gp.height = GridLayout.LayoutParams.WRAP_CONTENT;
        cell.setLayoutParams(gp);
        return cell;
    }


    private String ratingStars(Book b) {
        if (b.rating <= 0) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5; i++) sb.append(i < b.rating ? "★" : "☆");
        return sb.toString();
    }
    private String statusLabel(Book b) {
        if (!b.status.isEmpty()) return b.status;
        if (b.finished) return "Terminado";
        if (b.lastRead > 0) return "Leyendo";
        return "";
    }

    private String styleName(int style) {
        switch (style) {
            case 1: return "▦ Cuadrícula";
            case 2: return "☰ Lista";
            case 3: return "☰ Compacta";
            default: return "🪵 Estantería";
        }
    }

    private List<Book> shelfBooks(int kind) {
        List<Book> out = new ArrayList<>();
        for (Book b : books) {
            if (b.hidden) continue;
            if (kind == 0 && b.lastRead > 0 && !b.finished) out.add(b);
            else if (kind == 1 && b.favorite) out.add(b);
            else if (kind == 2) out.add(b);
        }
        out.sort((a, b) -> Long.compare(kind == 2 ? b.added : Math.max(b.lastRead, b.added),
                kind == 2 ? a.added : Math.max(a.lastRead, a.added)));
        if (out.size() > 12) return new ArrayList<>(out.subList(0, 12));
        return out;
    }

    private void addShelf(LinearLayout list, Theme t, String title, List<Book> shelf) {
        if (shelf.isEmpty()) return;
        TextView head = tv(title, 19, t.text, true);
        LinearLayout.LayoutParams hp = lpMatch(); hp.topMargin = dp(8); hp.bottomMargin = dp(8);
        list.addView(head, hp);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(2), dp(2), dp(2), dp(4));
        int coverW = prefs.getInt("coverSize", 1) == 0 ? 78 : prefs.getInt("coverSize", 1) == 2 ? 116 : 96;
        // Cada estantería muestra 12: una colección enorme no encola
        // cientos de portadas (el resto está en «Todos tus libros»).
        List<Book> shown = shelf.size() > 12 ? shelf.subList(0, 12) : shelf;
        for (Book b : shown) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setBackground(focusableBackground(t, t.surface, 14));
            makeFocusable(cell);
            cell.setPadding(dp(8), dp(8), dp(8), dp(8));
            cell.addView(coverView(b, t, coverW, (int) (coverW * 1.42f)));
            TextView tt = tv(b.title, 13, t.text, true);
            tt.setMaxLines(2); tt.setEllipsize(TextUtils.TruncateAt.END);
            tt.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tp = lp(dp(coverW + 8), LinearLayout.LayoutParams.WRAP_CONTENT);
            tp.topMargin = dp(6);
            cell.addView(tt, tp);
            if (prefs.getBoolean("showAuthor", true) && !b.author.isEmpty()) {
                TextView au = tv(b.author, 11, t.muted, false);
                au.setMaxLines(2); au.setEllipsize(TextUtils.TruncateAt.END); au.setGravity(Gravity.CENTER);
                cell.addView(au, lp(dp(coverW + 8), LinearLayout.LayoutParams.WRAP_CONTENT));
            }
            if (prefs.getBoolean("showProgress", true))
                cell.addView(tv(b.finished ? "✓ Terminado" : Math.round(b.progress * 100) + "%", 12, t.accent, true));
            cell.setContentDescription(bookDescription(b));
            cell.setOnClickListener(v -> openBook(b));
            cell.setOnLongClickListener(v -> { bookMenu(b); return true; });
            LinearLayout.LayoutParams cp = lpWrap(); cp.rightMargin = dp(10);
            row.addView(cell, cp);
        }
        hs.addView(row);
        list.addView(hs, lpMatch());
        int shelfStyle = prefs.getInt("shelfStyle", 0); // 0 madera, 1 minimalista, 2 acento, 3 sin barra
        if (shelfStyle != 3) {
            View shelfBar = new View(this);
            GradientDrawable wood = shelfStyle == 1
                    ? new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{t.muted, t.muted})
                    : shelfStyle == 2
                    ? new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{t.accent, blend(t.accent, t.bg, 0.45f), t.accent})
                    : new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{t.accent, 0xFF7C4A21, t.accent});
            wood.setCornerRadius(dp(4));
            shelfBar.setBackground(wood);
            LinearLayout.LayoutParams bp = lpMatch();
            bp.height = dp(shelfStyle == 1 ? 2 : 7); bp.bottomMargin = dp(16);
            list.addView(shelfBar, bp);
        }
    }

    private View bookCompactRow(Book b, Theme t) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(focusableBackground(t, t.surface, 12));
        makeFocusable(row);
        row.setPadding(dp(8), dp(7), dp(10), dp(7));
        row.addView(coverView(b, t, 38, 54));
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(10), 0, 0, 0);
        TextView title = tv((b.favorite ? "★ " : "") + b.title, 15, t.text, true);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(title);
        String meta = (prefs.getBoolean("showAuthor", true) && !b.author.isEmpty() ? b.author + " · " : "")
                + b.format + (prefs.getBoolean("showProgress", true) ? " · " + Math.round(b.progress * 100) + "%" : "");
        info.addView(tv(meta, 12, t.muted, false));
        row.addView(info, lp(0, LinearLayout.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) info.getLayoutParams()).weight = 1;
        row.setContentDescription(bookDescription(b));
        row.setOnClickListener(v -> openBook(b));
        row.setOnLongClickListener(v -> { bookMenu(b); return true; });
        LinearLayout.LayoutParams rp = lpMatch(); rp.bottomMargin = dp(7);
        row.setLayoutParams(rp);
        return row;
    }

    private boolean isPageFormat(Book b) { return b.format.equals("PDF") || b.format.equals("CBZ") || b.format.equals("CBR"); }

    private String humanSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.ROOT, "%.0f KB", bytes / 1024.0);
        return String.format(Locale.ROOT, "%.1f MB", bytes / 1048576.0);
    }

    private void bookMenu(Book b) {
        String[] opts = {"Abrir", b.favorite ? "Quitar de favoritos" : "★ Agregar a favoritos",
                "⭐ Calificar" + (b.rating > 0 ? " (" + ratingStars(b) + ")" : ""),
                "📌 Estado de lectura" + (statusLabel(b).isEmpty() ? "" : " (" + statusLabel(b) + ")"),
                b.finished ? "Marcar como no terminado" : "✓ Marcar terminado",
                "📁 Colección y etiquetas", "✏ Editar título, autor y serie", "🖼 Cambiar portada",
                b.hidden ? "🔓 Quitar de privados" : "🔒 Ocultar en privados (PIN)",
                "Reiniciar progreso", "Información", "Eliminar de la biblioteca"};
        dlg().setTitle(b.title).setItems(opts, (d, i) -> {
            switch (i) {
                case 0: openBook(b); break;
                case 1: b.favorite = !b.favorite; saveData(); showLibrary(); break;
                case 2: pickRating(b); break;
                case 3: pickStatus(b); break;
                case 4:
                    b.finished = !b.finished;
                    if (b.finished) { b.progress = 1; b.status = "Terminado"; }
                    else if (b.status.equals("Terminado")) b.status = "Leyendo";
                    saveData(); showLibrary(); break;
                case 5: editCollectionTags(b); break;
                case 6: editMetadata(b); break;
                case 7: pickCover(b); break;
                case 8: toggleHidden(b); break;
                case 9: b.progress = 0; b.unit = 0; b.unitRatio = 0; b.finished = false; saveData(); showLibrary(); break;
                case 10: bookInfo(b); break;
                case 11: confirmDelete(b); break;
            }
        }).show();
    }

    private void pickRating(Book b) {
        String[] opts = {"Sin calificar", "★☆☆☆☆ 1", "★★☆☆☆ 2", "★★★☆☆ 3", "★★★★☆ 4", "★★★★★ 5"};
        dlg().setTitle("⭐ Calificar «" + b.title + "»")
                .setItems(opts, (d, i) -> { b.rating = i; saveData(); showLibrary(); }).show();
    }
    private void pickStatus(Book b) {
        String[] opts = {"Sin estado", "Quiero leer", "Leyendo", "Pausado", "Terminado"};
        dlg().setTitle("📌 Estado de lectura")
                .setItems(opts, (d, i) -> {
                    b.status = i == 0 ? "" : opts[i];
                    b.finished = b.status.equals("Terminado");
                    if (b.finished) b.progress = 1;
                    saveData(); showLibrary();
                }).show();
    }

    // Privados con PIN local: oculta dentro de la app, NO cifra los
    // archivos. Hash nuevo PBKDF2 con sal (el SHA-256 pelón anterior se
    // acepta una vez y se migra al entrar bien) y bloqueo tras fallos:
    // antes se podía probar un PIN de 4 números sin límite de intentos.
    private String pinHash(String pin) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(new PBEKeySpec(pin.toCharArray(), salt, 60000, 256))
                    .getEncoded();
            return "pbkdf2$60000$"
                    + android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP) + "$"
                    + android.util.Base64.encodeToString(hash, android.util.Base64.NO_WRAP);
        } catch (Exception e) { return ""; }
    }
    private boolean pinMatches(String pin, String stored) {
        try {
            if (stored == null || stored.isEmpty()) return false;
            if (!stored.startsWith("pbkdf2$")) {
                // Formato viejo SHA-256: se acepta y unlockPrivate lo migra.
                byte[] digest = MessageDigest.getInstance("SHA-256")
                        .digest(("TuLibroFlow:" + pin).getBytes(StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                for (byte x : digest) sb.append(String.format(Locale.ROOT, "%02x", x));
                return MessageDigest.isEqual(sb.toString().getBytes(StandardCharsets.UTF_8),
                        stored.getBytes(StandardCharsets.UTF_8));
            }
            String[] parts = stored.split("\\$");
            if (parts.length != 4) return false;
            int iter = Integer.parseInt(parts[1]);
            if (iter < 10000 || iter > 1000000) return false;
            byte[] salt = android.util.Base64.decode(parts[2], android.util.Base64.NO_WRAP);
            byte[] expected = android.util.Base64.decode(parts[3], android.util.Base64.NO_WRAP);
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(new PBEKeySpec(pin.toCharArray(), salt, iter, expected.length * 8))
                    .getEncoded();
            return MessageDigest.isEqual(hash, expected);
        } catch (Exception e) { return false; }
    }
    private boolean hasPin() { return !prefs.getString("pinHash", "").isEmpty(); }
    private void pinDialog(String title, java.util.function.Consumer<String> onPin) {
        EditText input = input();
        input.setHint("PIN de 4 a 8 números");
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        dlg().setTitle(title)
                .setMessage("Oculta los libros privados dentro de la app; no cifra los archivos.")
                .setView(input)
                .setPositiveButton("Aceptar", (d, i) -> onPin.accept(input.getText().toString().trim()))
                .setNegativeButton("Cancelar", null).show();
    }
    private void setPin(Runnable after) {
        pinDialog("🔒 Crear PIN de privados", pin -> {
            if (pin.length() < 4 || pin.length() > 8) { toast("El PIN debe tener de 4 a 8 números"); return; }
            pinDialog("🔒 Repite el PIN", again -> {
                if (!pin.equals(again)) { toast("Los PIN no coinciden"); return; }
                prefs.edit().putString("pinHash", pinHash(pin)).apply();
                privateUnlocked = true;
                toast("✓ PIN creado");
                if (after != null) after.run();
            });
        });
    }
    private void unlockPrivate(Runnable after) {
        if (!hasPin()) { setPin(after); return; }
        long lockUntil = prefs.getLong("pinLockUntil", 0);
        long now = System.currentTimeMillis();
        if (now < lockUntil) {
            toast("Demasiados intentos: espera " + ((lockUntil - now + 999) / 1000) + " s");
            return;
        }
        pinDialog("🔒 Escribe tu PIN", pin -> {
            String stored = prefs.getString("pinHash", "");
            if (pinMatches(pin, stored)) {
                SharedPreferences.Editor ed = prefs.edit()
                        .remove("pinFails").remove("pinLockUntil");
                // Migra el hash viejo SHA-256 al nuevo con sal.
                if (!stored.startsWith("pbkdf2$")) ed.putString("pinHash", pinHash(pin));
                ed.apply();
                privateUnlocked = true;
                if (after != null) after.run();
            } else {
                int fails = prefs.getInt("pinFails", 0) + 1;
                if (fails >= 5) {
                    prefs.edit().remove("pinFails")
                            .putLong("pinLockUntil", System.currentTimeMillis() + 30000).apply();
                    toast("PIN incorrecto. Bloqueado 30 s por seguridad");
                } else {
                    prefs.edit().putInt("pinFails", fails).apply();
                    toast("PIN incorrecto (" + fails + "/5)");
                }
            }
        });
    }
    private void toggleHidden(Book b) {
        if (b.hidden) {
            if (!privateUnlocked) { unlockPrivate(() -> toggleHidden(b)); return; }
            b.hidden = false; saveData(); showLibrary(); toast("🔓 Libro fuera de privados");
            return;
        }
        Runnable hide = () -> {
            b.hidden = true; saveData();
            if (filter.equals("🔒 Privados")) filter = "Todos";
            showLibrary(); toast("🔒 Libro oculto en Privados");
        };
        if (!hasPin()) setPin(hide);
        else if (!privateUnlocked) unlockPrivate(hide);
        else hide.run();
    }

    private void bookInfo(Book b) {
        SimpleDateFormat df = new SimpleDateFormat("d MMM yyyy HH:mm", new Locale("es", "MX"));
        String msg = "Título: " + b.title
                + "\nAutor: " + (b.author.isEmpty() ? "—" : b.author)
                + (b.series.isEmpty() ? "" : "\nSerie: " + b.series)
                + (b.collection.isEmpty() ? "" : "\nColección: " + b.collection)
                + "\nFormato: " + b.format
                + "\nTamaño: " + humanSize(b.size)
                + (b.totalUnits > 0 ? "\n" + (isPageFormat(b) ? "Páginas" : "Capítulos") + ": " + b.totalUnits : "")
                + "\nProgreso: " + Math.round(b.progress * 100) + "%"
                + (b.rating > 0 ? "\nCalificación: " + ratingStars(b) : "")
                + (statusLabel(b).isEmpty() ? "" : "\nEstado: " + statusLabel(b))
                + (b.hidden ? "\n🔒 Privado" : "")
                + "\nTiempo de lectura: " + humanTime(b.readingMillis)
                + "\nAgregado: " + df.format(new Date(b.added))
                + (b.lastRead > 0 ? "\nÚltima lectura: " + df.format(new Date(b.lastRead)) : "");
        dlg().setTitle("Información").setMessage(msg)
                .setPositiveButton("Cerrar", null).show();
    }

    private String humanTime(long ms) {
        long min = ms / 60000;
        if (min < 1) return "menos de 1 min";
        if (min < 60) return min + " min";
        return (min / 60) + " h " + (min % 60) + " min";
    }

    private void removeBookExtras(Book b) {
        for (Bookmark m : bookmarks) if (m.bookId.equals(b.id)) bookmarks.remove(m);
        for (Highlight h : highlights) if (h.bookId.equals(b.id)) highlights.remove(h);
    }

    private void confirmDelete(Book b) {
        dlg().setTitle("Eliminar libro")
                .setMessage("¿Eliminar «" + b.title + "» de la biblioteca? Se borra la copia guardada en la app y sus marcadores. El archivo original de tu teléfono no se toca.")
                .setPositiveButton("Eliminar", (d, i) -> {
                    if (b.sourcePath == null || b.sourcePath.isEmpty()) bookFile(b).delete();
                    if (!b.coverName.isEmpty()) new File(coversDir(), b.coverName).delete();
                    removeBookExtras(b);
                    books.remove(b);
                    saveData(); showLibrary();
                    toast("Libro eliminado");
                })
                .setNegativeButton("Cancelar", null).show();
    }

    // ---------- Escaneo automático y opciones de biblioteca ----------
    private boolean hasScanAccess() {
        if (Build.VERSION.SDK_INT >= 30) return Environment.isExternalStorageManager();
        return checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestScanAccess() {
        scanAfterPermission = true;
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
                toast("Activa «Permitir acceso a todos los archivos» y vuelve: escanearé tus libros automáticamente");
            } else {
                requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, REQ_SCAN_PERM);
            }
        } catch (Exception e) {
            try { startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)); }
            catch (Exception ignored) { toast("No se pudo abrir el ajuste de acceso a archivos"); }
        }
    }

    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        super.onRequestPermissionsResult(req, perms, results);
        if (req == REQ_SCAN_PERM && hasScanAccess()) scanLibrary(true);
        else if (req == REQ_SCAN_PERM) toast("Sin acceso no puedo escanear; puedes elegir una carpeta de libros");
    }

    private void pickScanFolder() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i, REQ_TREE);
    }

    private String formatForName(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".epub")) return "EPUB";
        if (lower.endsWith(".pdf")) return "PDF";
        if (lower.endsWith(".cbz")) return "CBZ";
        if (lower.endsWith(".cbr") || lower.endsWith(".rar")) return "CBR";
        if (lower.endsWith(".docx")) return "DOCX";
        if (lower.endsWith(".odt")) return "ODT";
        if (lower.endsWith(".rtf")) return "RTF";
        if (lower.endsWith(".mobi") || lower.endsWith(".azw")) return "MOBI";
        if (lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".fb2")
                || lower.endsWith(".html") || lower.endsWith(".htm")) return "TXT";
        return null;
    }

    private boolean alreadyInLibrary(String sourcePath, String title, long size, String format) {
        for (Book b : books) {
            if (!sourcePath.isEmpty() && sourcePath.equals(b.sourcePath)) return true;
            if (b.size == size && b.format.equals(format)
                    && b.title.equalsIgnoreCase(title)) return true;
        }
        return false;
    }

    private void scanLibrary(boolean manual) {
        if (scanning) { if (manual) toast("Ya estoy escaneando tus libros…"); return; }
        scanning = true;
        scanStatus = "🔎 Escaneando tu teléfono en busca de libros…";
        // El escaneo automático no redibuja la biblioteca al arrancar:
        // reconstruir todas las tarjetas a los 600 ms se notaba como un
        // tirón justo al abrir. Solo el manual muestra el avance.
        if (manual && current == null) showLibrary();
        new Thread(() -> {
            int added = 0, found = 0;
            try {
                List<File> files = new ArrayList<>();
                File root = Environment.getExternalStorageDirectory();
                String[] folders = {"Download", "Downloads", "Documents", "Books", "eBooks", "Ebooks",
                        "Libros", "Libro", "ReadEra", "MoonReader", "DCIM/Documents"};
                if (root != null) {
                    File[] rootFiles = root.listFiles();
                    if (rootFiles != null) for (File f : rootFiles) if (f.isFile()) files.add(f);
                    for (String name : folders) collectBookFiles(new File(root, name), 0, files);
                }
                for (File f : files) {
                    String format = formatForName(f.getName());
                    if (format == null) continue;
                    long size = f.length();
                    if (size < 10240 || size > 500L * 1024 * 1024) continue;
                    if (format.equals("TXT") && size < 20480) continue;
                    found++;
                    String title = f.getName().replaceAll("(?i)\\.(epub|pdf|txt|md|cbz|cbr|rar|docx|odt|rtf|mobi|azw|fb2|html|htm)$", "")
                            .replace('_', ' ').trim();
                    String path;
                    try { path = f.getCanonicalPath(); } catch (Exception e) { path = f.getAbsolutePath(); }
                    if (alreadyInLibrary(path, title, size, format)) continue;
                    Book b = new Book();
                    b.format = format; b.title = title; b.size = size;
                    b.sourcePath = path;
                    b.fileName = b.id + "." + format.toLowerCase(Locale.ROOT);
                    b.added = f.lastModified() > 0 ? f.lastModified() : System.currentTimeMillis();
                    String parent = f.getParentFile() == null ? "" : f.getParentFile().getName();
                    if (!parent.isEmpty() && !parent.equalsIgnoreCase("Download")
                            && !parent.equalsIgnoreCase("Downloads") && !parent.equalsIgnoreCase("Documents"))
                        b.collection = parent;
                    try { extractMetadata(b); } catch (Exception ignored) { }
                    books.add(0, b);
                    added++;
                    if (added >= 300) break;
                }
                String tree = prefs.getString("scanTreeUri", "");
                if (!tree.isEmpty()) {
                    int[] treeAdded = scanTree(Uri.parse(tree));
                    added += treeAdded[0]; found += treeAdded[1];
                }
            } catch (Exception ignored) { }
            final int addedF = added, foundF = found;
            handler.post(() -> {
                scanning = false;
                prefs.edit().putLong("lastScan", System.currentTimeMillis()).apply();
                scanStatus = addedF > 0
                        ? "✓ Escaneo listo: " + addedF + " libro(s) nuevo(s) agregados"
                        : foundF > 0 ? "✓ Escaneo listo: no había libros nuevos"
                        : hasScanAccess() || !prefs.getString("scanTreeUri", "").isEmpty()
                            ? "Escaneo listo: no encontré libros en Download, Documents ni carpetas de libros"
                            : "🔎 Activa el acceso a archivos o elige una carpeta para escanear automáticamente";
                saveData();
                // Sin libros nuevos no hay nada que redibujar; el estado
                // queda guardado y se ve la próxima vez que entres.
                if (current == null && (manual || addedF > 0)) showLibrary();
                if (manual || addedF > 0) toast(scanStatus);
            });
        }).start();
    }

    private void collectBookFiles(File dir, int depth, List<File> out) {
        if (dir == null || depth > 4 || out.size() > 2500) return;
        File[] children;
        try { children = dir.listFiles(); } catch (Exception e) { return; }
        if (children == null) return;
        for (File f : children) {
            String name = f.getName();
            if (name.startsWith(".")) continue;
            if (f.isDirectory()) {
                String lower = name.toLowerCase(Locale.ROOT);
                if (lower.equals("android") || lower.equals("whatsapp") || lower.equals("cache")
                        || lower.equals(".thumbnails")) continue;
                collectBookFiles(f, depth + 1, out);
            } else if (formatForName(name) != null) out.add(f);
            if (out.size() > 2500) return;
        }
    }

    private int[] scanTree(Uri treeUri) {
        int added = 0, found = 0;
        try {
            String rootId = DocumentsContract.getTreeDocumentId(treeUri);
            List<String> queue = new ArrayList<>();
            queue.add(rootId);
            int guard = 0;
            while (!queue.isEmpty() && guard++ < 300) {
                String parentId = queue.remove(0);
                Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId);
                try (Cursor c = getContentResolver().query(children,
                        new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                                DocumentsContract.Document.COLUMN_MIME_TYPE,
                                DocumentsContract.Document.COLUMN_SIZE}, null, null, null)) {
                    if (c == null) continue;
                    while (c.moveToNext()) {
                        String docId = c.getString(0);
                        String name = c.getString(1) == null ? "" : c.getString(1);
                        String mime = c.getString(2) == null ? "" : c.getString(2);
                        long size = c.isNull(3) ? 0 : c.getLong(3);
                        if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                            if (!name.startsWith(".")) queue.add(docId);
                            continue;
                        }
                        String format = formatForName(name);
                        if (format == null || size < 10240) continue;
                        if (format.equals("TXT") && size < 20480) continue;
                        found++;
                        String title = name.replaceAll("(?i)\\.(epub|pdf|txt|md|cbz|cbr|rar|docx|odt|rtf|mobi|azw|fb2|html|htm)$", "")
                                .replace('_', ' ').trim();
                        if (alreadyInLibrary("", title, size, format)) continue;
                        Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
                        try { importOne(docUri); added++; } catch (Exception ignored) { }
                        if (added >= 300) return new int[]{added, found};
                    }
                }
            }
        } catch (Exception ignored) { }
        return new int[]{added, found};
    }

    // Créditos del creador, visibles en Ajustes (⚙ Opciones y Aa).
    private void addCredits(LinearLayout box, Theme t) {
        TextView head = tv("Créditos", 17, t.text, true);
        LinearLayout.LayoutParams hp = lpMatch(); hp.topMargin = dp(24);
        box.addView(head, hp);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(focusableBackground(t, t.surface, 16));
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.addView(tv("📚 Tu Libro Flow v" + appVersion(), 17, t.text, true));
        card.addView(tv("Creado por Brandon Alberto Mendoza Morales (zakponeck)", 15, t.text, false));
        card.addView(tv("Código original desde cero. Universal: teléfono, tablet, "
                + "plegable, TV y E-Ink, desde Android 7. Arquitecturas: arm64-v8a, "
                + "armeabi-v7a, x86_64 y x86 en un solo APK (sin código nativo, "
                + "páginas de 16 KB). Sin DRM, AZW3 ni DjVu.",
                13, t.muted, false));
        LinearLayout.LayoutParams cp = lpMatch(); cp.topMargin = dp(10);
        box.addView(card, cp);
        Button mail = btn("✉ vargvikernes05@gmail.com", t.accent, t.onAccent);
        mail.setContentDescription("Escribir a zakponeck: vargvikernes05@gmail.com");
        mail.setOnClickListener(v -> {
            try {
                Intent i = new Intent(Intent.ACTION_SENDTO,
                        Uri.parse("mailto:vargvikernes05@gmail.com"));
                i.putExtra(Intent.EXTRA_SUBJECT, "Tu Libro Flow v" + appVersion());
                startActivity(i);
            } catch (Exception e) {
                toast("Correo del creador: vargvikernes05@gmail.com");
            }
        });
        box.addView(mail, optionLp());
        Button novedades = btn("✨ Novedades v" + appVersion(), t.surface, t.text);
        novedades.setOnClickListener(v -> dlg()
                .setTitle("✨ Novedades v" + appVersion())
                .setMessage("• Seguridad WebDAV: un servidor disfrazado tipo 127.evil.com ya no pasa como red local; tu usuario y contraseña solo viajan por https o a una IP real de tu WiFi.\n"
                        + "• El resumen de estudio ya no corta frases en abreviaturas como Lic., Dr. o Art. (útil en textos jurídicos) y el plan para terminar muestra la velocidad real que usa en el cálculo.\n"
                        + "• Antes: los diálogos ya no se enciman: una sola acción por diálogo, "
                        + "el siguiente espera a que el anterior termine de cerrarse y un "
                        + "doble toque rápido no dispara la opción dos veces.\n"
                        + "• Nada se lee a medias en silencio: capítulo EPUB, portada, TXT, "
                        + "DOCX/ODT, MOBI, catálogo OPDS/WebDAV y respaldo JSON que pasen "
                        + "su tope ahora avisan o se saltan, en vez de mostrarse cortados "
                        + "como si el archivo estuviera dañado.\n"
                        + "• Importar el respaldo ZIP completo ya no sobrescribe tu "
                        + "biblioteca a mitad de camino: cada archivo entra completo o no "
                        + "entra, con topes de archivos y tamaño total. Igual al importar "
                        + "libros desde un ZIP (sin archivos a medias huérfanos).\n"
                        + "• PIN de privados más fuerte: hash con sal, bloqueo de 30 s tras "
                        + "5 intentos fallidos y texto claro de que oculta, no cifra.\n\n"
                        + "Sin DRM, AZW3 ni DjVu. 👑 zakponeck · vargvikernes05@gmail.com")
                .setPositiveButton("Entendido", null).show());
        box.addView(novedades, optionLp());
    }

    private void libraryOptions() {
        Theme t = theme();
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(14), dp(22), dp(14));
        sv.addView(box);
        box.addView(tv("Escaneo automático", 17, t.text, true));
        box.addView(tv("Al abrir, busca libros nuevos en Download, Documents y carpetas de libros, sin duplicar los que ya tienes.", 13, t.muted, false));
        addOptionCheck(box, t, "Escanear automáticamente al iniciar", "autoScan", true);
        Button scanNow = btn(scanning ? "🔎 Escaneando…" : "🔎 Escanear ahora", t.accent, t.onAccent);
        scanNow.setOnClickListener(v -> scanLibrary(true));
        box.addView(scanNow, optionLp());
        Button folder = btn("📁 Elegir carpeta de libros para escanear", t.surface, t.text);
        folder.setOnClickListener(v -> pickScanFolder());
        box.addView(folder, optionLp());
        if (!hasScanAccess()) {
            Button allow = btn("🔓 Activar acceso a archivos", t.surface, t.text);
            allow.setOnClickListener(v -> requestScanAccess());
            box.addView(allow, optionLp());
        }
        long last = prefs.getLong("lastScan", 0);
        box.addView(tv(last > 0 ? "Último escaneo: " + new SimpleDateFormat("d MMM HH:mm", new Locale("es", "MX")).format(new Date(last))
                : "Todavía no se completa un escaneo.", 12, t.muted, false));

        TextView libHead = tv("Biblioteca bonita", 17, t.text, true);
        LinearLayout.LayoutParams lh = lpMatch(); lh.topMargin = dp(20);
        box.addView(libHead, lh);
        Button style = btn("Vista: " + styleName(prefs.getInt("libraryStyle", 0)), t.surface, t.text);
        style.setOnClickListener(v -> {
            int next = (prefs.getInt("libraryStyle", 0) + 1) % 4;
            prefs.edit().putInt("libraryStyle", next).apply();
            style.setText("Vista: " + styleName(next));
        });
        box.addView(style, optionLp());
        Button cols = btn("Columnas en cuadrícula: " + prefs.getInt("gridCols", 3), t.surface, t.text);
        cols.setOnClickListener(v -> {
            int next = prefs.getInt("gridCols", 3) >= 4 ? 2 : prefs.getInt("gridCols", 3) + 1;
            prefs.edit().putInt("gridCols", next).apply();
            cols.setText("Columnas en cuadrícula: " + next);
        });
        box.addView(cols, optionLp());
        String[] coverNames = {"Pequeñas", "Normales", "Grandes"};
        Button cover = btn("Portadas en estantería: " + coverNames[prefs.getInt("coverSize", 1)], t.surface, t.text);
        cover.setOnClickListener(v -> {
            int next = (prefs.getInt("coverSize", 1) + 1) % 3;
            prefs.edit().putInt("coverSize", next).apply();
            cover.setText("Portadas en estantería: " + coverNames[next]);
        });
        box.addView(cover, optionLp());
        addOptionCheck(box, t, "Mostrar autor", "showAuthor", true);
        addOptionCheck(box, t, "Mostrar progreso", "showProgress", true);
        addOptionCheck(box, t, "Mostrar formato en portada", "showFormat", true);
        Button sort = btn("↕ Ordenar biblioteca", t.surface, t.text);
        sort.setOnClickListener(v -> pickSort());
        box.addView(sort, optionLp());
        Button themeBtn = btn("🎨 Tema: " + theme().name, t.surface, t.text);
        themeBtn.setOnClickListener(v -> pickTheme(() -> { }));
        box.addView(themeBtn, optionLp());
        Button custom = btn("🎨 Tema personalizado", t.surface, t.text);
        custom.setOnClickListener(v -> customThemeDialog());
        box.addView(custom, optionLp());

        TextView m3Head = tv("Material 3 y E-Ink", 17, t.text, true);
        LinearLayout.LayoutParams mh = lpMatch(); mh.topMargin = dp(20);
        box.addView(m3Head, mh);
        box.addView(tv("Interfaz Material 3 expresiva: botones píldora, tarjetas más redondeadas y ripple. El modo E-Ink pone todo en blanco y negro, portadas en gris y bordes nítidos, como tinta electrónica.", 13, t.muted, false));
        CheckBox einkCheck = check();
        einkCheck.setMinHeight(dp(48));
        einkCheck.setText("🖤 Modo E-Ink (blanco y negro)");
        einkCheck.setTextColor(t.text);
        einkCheck.setChecked(eink());
        einkCheck.setOnCheckedChangeListener((v, checked) -> {
            prefs.edit().putBoolean("einkMode", checked).apply();
            toast(checked ? "Modo E-Ink activado" : "Modo E-Ink desactivado");
        });
        box.addView(einkCheck, lpMatch());
        Button opds = btn("🌐 Catálogos OPDS (libros gratis)", t.surface, t.text);
        opds.setOnClickListener(v -> opdsDialog());
        box.addView(opds, optionLp());
        Button webdav = btn("☁ Sincronizar respaldo por WebDAV", t.surface, t.text);
        webdav.setOnClickListener(v -> webdavDialog());
        box.addView(webdav, optionLp());
        Button searchAll = btn("🔍 Buscar en todos los libros", t.surface, t.text);
        searchAll.setOnClickListener(v -> searchAllBooks());
        box.addView(searchAll, optionLp());
        Button dup = btn("🧹 Detectar duplicados", t.surface, t.text);
        dup.setOnClickListener(v -> showDuplicates());
        box.addView(dup, optionLp());

        TextView proHead = tv("Personalización Pro", 17, t.text, true);
        LinearLayout.LayoutParams ph = lpMatch(); ph.topMargin = dp(20);
        box.addView(proHead, ph);
        box.addView(tv("Perfiles de lectura, acento, tarjetas, estantería, fondo del lector, privados con PIN, vocabulario y exportar tu personalización. Todo gratis, sin copiar funciones pagadas de otras apps.", 13, t.muted, false));
        Button profiles = btn("🎛 Perfiles de lectura (Novela, Estudio, Noche…)", t.surface, t.text);
        profiles.setOnClickListener(v -> pickReadingProfile(false));
        box.addView(profiles, optionLp());
        Button accentBtn = btn("🎨 Color de acento: " + ACCENT_NAMES[prefs.getInt("accentPreset", 0)], t.surface, t.text);
        accentBtn.setOnClickListener(v -> {
            int next = (prefs.getInt("accentPreset", 0) + 1) % ACCENT_NAMES.length;
            prefs.edit().putInt("accentPreset", next).apply();
            accentBtn.setText("🎨 Color de acento: " + ACCENT_NAMES[next]);
        });
        box.addView(accentBtn, optionLp());
        String[] cardNames = {"Rectas", "Suaves (Material 3)", "Muy redondeadas"};
        Button cardBtn = btn("▢ Tarjetas: " + cardNames[prefs.getInt("cardRadius", 1)], t.surface, t.text);
        cardBtn.setOnClickListener(v -> {
            int next = (prefs.getInt("cardRadius", 1) + 1) % cardNames.length;
            prefs.edit().putInt("cardRadius", next).apply();
            cardBtn.setText("▢ Tarjetas: " + cardNames[next]);
        });
        box.addView(cardBtn, optionLp());
        String[] shelfNames = {"Madera", "Minimalista", "Color de acento", "Sin barra"};
        Button shelfBtn = btn("🪵 Estantería: " + shelfNames[prefs.getInt("shelfStyle", 0)], t.surface, t.text);
        shelfBtn.setOnClickListener(v -> {
            int next = (prefs.getInt("shelfStyle", 0) + 1) % shelfNames.length;
            prefs.edit().putInt("shelfStyle", next).apply();
            shelfBtn.setText("🪵 Estantería: " + shelfNames[next]);
        });
        box.addView(shelfBtn, optionLp());
        String[] bgNames = {"Liso", "Papel rayado", "Puntos", "Degradado", "Viñeta suave"};
        Button bgBtn = btn("🖼 Fondo del lector: " + bgNames[prefs.getInt("bgTexture", 0)], t.surface, t.text);
        bgBtn.setOnClickListener(v -> {
            int next = (prefs.getInt("bgTexture", 0) + 1) % bgNames.length;
            prefs.edit().putInt("bgTexture", next).apply();
            bgBtn.setText("🖼 Fondo del lector: " + bgNames[next]);
        });
        box.addView(bgBtn, optionLp());
        addOptionCheck(box, t, "Mostrar calificación y estado en biblioteca", "showRating", true);
        Button pinBtn = btn(hasPin() ? "🔒 PIN de privados: cambiar / bloquear" : "🔒 Crear PIN de privados", t.surface, t.text);
        pinBtn.setOnClickListener(v -> {
            if (!hasPin()) { setPin(null); return; }
            String[] opts = {"Cambiar PIN", "Bloquear privados ahora", "Quitar PIN"};
            dlg().setTitle("🔒 Privados").setItems(opts, (d, i) -> {
                if (i == 0) unlockPrivate(() -> setPin(null));
                else if (i == 1) { privateUnlocked = false; if (filter.equals("🔒 Privados")) filter = "Todos"; toast("🔒 Privados bloqueados"); }
                else unlockPrivate(() -> {
                    prefs.edit().remove("pinHash").remove("pinFails").remove("pinLockUntil").apply();
                    privateUnlocked = false;
                    for (Book bk : books) bk.hidden = false;
                    saveData(); toast("PIN quitado; los libros privados volvieron a verse");
                });
            }).show();
        });
        box.addView(pinBtn, optionLp());
        Button vocabBtn = btn("📝 Mi vocabulario", t.surface, t.text);
        vocabBtn.setOnClickListener(v -> showVocabulary());
        box.addView(vocabBtn, optionLp());
        Button studyBtn = btn("🧠 Herramientas de estudio (resumen, tarjetas, diccionario)", t.surface, t.text);
        studyBtn.setOnClickListener(v -> studyToolsDialog());
        box.addView(studyBtn, optionLp());
        Button exportStyle = btn("↗ Exportar personalización", t.surface, t.text);
        exportStyle.setOnClickListener(v -> exportPersonalization());
        box.addView(exportStyle, optionLp());
        Button importStyle = btn("↙ Importar personalización (pegar texto)", t.surface, t.text);
        importStyle.setOnClickListener(v -> importPersonalization());
        box.addView(importStyle, optionLp());

        TextView compatHead = tv("Compatibilidad y arquitecturas", 17, t.text, true);
        LinearLayout.LayoutParams ch = lpMatch(); ch.topMargin = dp(20);
        box.addView(compatHead, ch);
        StringBuilder abis = new StringBuilder();
        for (String abi : Build.SUPPORTED_ABIS) {
            if (abis.length() > 0) abis.append(", ");
            abis.append(abi);
        }
        boolean is64 = Build.SUPPORTED_64_BIT_ABIS != null && Build.SUPPORTED_64_BIT_ABIS.length > 0;
        int sw = getResources().getConfiguration().smallestScreenWidthDp;
        String form = isTv() ? "TV" : sw >= 600 ? "tablet / plegable abierto"
                : sw >= 480 ? "plegable / pantalla grande" : "teléfono";
        box.addView(tv("Este equipo: Android " + Build.VERSION.RELEASE + " (API "
                + Build.VERSION.SDK_INT + ") · " + form + " · "
                + (is64 ? "64 bits" : "32 bits") + "\nArquitectura del equipo: " + abis
                + "\nEste APK es universal: arm64-v8a, armeabi-v7a, x86_64 y x86, "
                + "desde Android 7, sin código nativo propio y con alineación de "
                + "página de 16 KB. Un solo archivo instala en teléfono, tablet, "
                + "plegable, TV y E-Ink; por eso pesa poco frente a lectores con "
                + "librerías nativas por arquitectura.", 13, t.muted, false));

        addCredits(box, t);
        dlg().setTitle("⚙ Opciones y ajustes").setView(sv)
                .setPositiveButton("Listo", (d, i) -> showLibrary()).show();
    }

    private LinearLayout.LayoutParams optionLp() {
        LinearLayout.LayoutParams p = lpMatch(); p.topMargin = dp(10); return p;
    }
    private void addOptionCheck(LinearLayout box, Theme t, String label, String key, boolean def) {
        CheckBox c = check();
        c.setMinHeight(dp(48));
        c.setText(label); c.setTextColor(t.text);
        c.setChecked(prefs.getBoolean(key, def));
        c.setOnCheckedChangeListener((v, checked) -> prefs.edit().putBoolean(key, checked).apply());
        box.addView(c, lpMatch());
    }

    // Perfiles de lectura: paquetes de ajustes de un toque (global o por libro).
    private void pickReadingProfile(boolean inReader) {
        String[] opts = {
            "📖 Novela — serif, justificado, papel",
            "⚖ Estudio jurídico — sans, subrayar y notas",
            "🌙 Noche suave — oscuro, cálido, brillo bajo",
            "🔠 Letra grande — accesible",
            "🖤 E-Ink — blanco y negro",
            "🎌 Manga / cómic — doble página y recorte",
            "☀ Día claro — Material 3 naranja"
        };
        dlg().setTitle("🎛 Perfil de lectura"
                        + (inReader && perBookOn() ? " (solo este libro)" : ""))
                .setItems(opts, (d, i) -> applyReadingProfile(i, inReader)).show();
    }
    private void applyReadingProfile(int i, boolean inReader) {
        SharedPreferences.Editor e = prefs.edit();
        java.util.function.BiConsumer<String, Integer> pi = (k, v) ->
                e.putInt(inReader && perBookOn() ? bookKey(k) : k, v);
        java.util.function.BiConsumer<String, Boolean> pb = (k, v) ->
                e.putBoolean(inReader && perBookOn() ? bookKey(k) : k, v);
        switch (i) {
            case 0:
                pi.accept("fontSize", 19); pi.accept("lineSpacing", 155); pi.accept("margin", 26);
                pi.accept("textAlign", 1); pi.accept("fontFamily", 0); pi.accept("bgTexture", 1);
                pi.accept("letterSpacing", 0); pi.accept("warmFilter", 0);
                if (!(inReader && perBookOn())) { e.putInt("theme", 2); e.putBoolean("einkMode", false); e.putBoolean("customTheme", false); }
                else pi.accept("theme", 2);
                break;
            case 1:
                pi.accept("fontSize", 18); pi.accept("lineSpacing", 150); pi.accept("margin", 20);
                pi.accept("textAlign", 0); pi.accept("fontFamily", 1); pi.accept("bgTexture", 0);
                pi.accept("letterSpacing", 1);
                if (!(inReader && perBookOn())) { e.putInt("theme", 8); e.putBoolean("einkMode", false); e.putBoolean("customTheme", false); }
                else pi.accept("theme", 8);
                break;
            case 2:
                pi.accept("fontSize", 19); pi.accept("lineSpacing", 160); pi.accept("margin", 24);
                pi.accept("warmFilter", 22); pi.accept("brightness", 35); pi.accept("bgTexture", 4);
                if (!(inReader && perBookOn())) { e.putInt("theme", 3); e.putBoolean("einkMode", false); e.putBoolean("customTheme", false); }
                else pi.accept("theme", 3);
                break;
            case 3:
                pi.accept("fontSize", 24); pi.accept("lineSpacing", 175); pi.accept("margin", 18);
                pi.accept("textAlign", 0); pi.accept("fontFamily", 1); pi.accept("letterSpacing", 3);
                pb.accept("boldText", true);
                break;
            case 4:
                e.putBoolean("einkMode", true);
                pi.accept("fontSize", 19); pi.accept("lineSpacing", 150); pi.accept("bgTexture", 0);
                pi.accept("warmFilter", 0);
                break;
            case 5:
                pb.accept("doublePage", true); pb.accept("pageCrop", true); pb.accept("pageInvert", false);
                pi.accept("bgTexture", 0);
                if (!(inReader && perBookOn())) { e.putInt("theme", 4); e.putBoolean("einkMode", false); }
                else pi.accept("theme", 4);
                break;
            default:
                pi.accept("fontSize", 18); pi.accept("lineSpacing", 145); pi.accept("margin", 22);
                pi.accept("warmFilter", 0); pi.accept("brightness", 0); pi.accept("bgTexture", 3);
                if (!(inReader && perBookOn())) { e.putInt("theme", 8); e.putBoolean("einkMode", false); e.putBoolean("customTheme", false); }
                else pi.accept("theme", 8);
        }
        e.apply();
        toast("✓ Perfil aplicado");
        if (inReader && current != null) { saveReaderPosition(); showReader(); }
        else showLibrary();
    }

    // Vocabulario personal: palabras guardadas con nota, buscables y exportables.
    private JSONArray vocabulary() {
        try { return new JSONArray(prefs.getString("vocabJson", "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }
    private void saveVocabulary(JSONArray a) {
        prefs.edit().putString("vocabJson", a.toString()).apply();
    }
    private void addVocabulary(String word, String context) {
        EditText note = input();
        note.setHint("Significado o nota tuya (opcional)");
        dlg().setTitle("📝 Guardar «" + word + "»")
                .setView(note)
                .setPositiveButton("Guardar", (d, i) -> {
                    try {
                        JSONArray a = vocabulary();
                        JSONObject o = new JSONObject();
                        o.put("word", word);
                        o.put("note", note.getText().toString().trim());
                        o.put("book", current == null ? "" : current.title);
                        o.put("context", context == null ? "" : context.substring(0, Math.min(220, context.length())));
                        o.put("time", System.currentTimeMillis());
                        a.put(o);
                        saveVocabulary(a);
                        toast("✓ Guardado en Mi vocabulario");
                    } catch (Exception e) { toast("No se pudo guardar"); }
                }).setNegativeButton("Cancelar", null).show();
    }
    private void showVocabulary() {
        JSONArray a = vocabulary();
        if (a.length() == 0) {
            toast("Tu vocabulario está vacío: selecciona una palabra en un libro y guárdala desde Diccionario");
            return;
        }
        String[] items = new String[a.length()];
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            items[i] = "📝 " + (o == null ? "" : o.optString("word"))
                    + (o != null && !o.optString("note").isEmpty() ? " — " + o.optString("note") : "");
        }
        dlg().setTitle("📝 Mi vocabulario (" + a.length() + ")")
                .setItems(items, (d, i) -> {
                    JSONObject o = a.optJSONObject(i);
                    if (o == null) return;
                    dlg().setTitle("📝 " + o.optString("word"))
                            .setMessage((o.optString("note").isEmpty() ? "" : o.optString("note") + "\n\n")
                                    + (o.optString("context").isEmpty() ? "" : "«" + o.optString("context") + "»\n")
                                    + o.optString("book"))
                            .setPositiveButton("Cerrar", null)
                            .setNeutralButton("Eliminar", (d2, j) -> {
                                JSONArray next = new JSONArray();
                                for (int k = 0; k < a.length(); k++) if (k != i) next.put(a.opt(k));
                                saveVocabulary(next);
                                toast("Palabra eliminada");
                            }).show();
                })
                .setPositiveButton("Compartir todo", (d, i) -> {
                    StringBuilder sb = new StringBuilder("Mi vocabulario — Tu Libro Flow\n\n");
                    for (int k = 0; k < a.length(); k++) {
                        JSONObject o = a.optJSONObject(k);
                        if (o == null) continue;
                        sb.append("• ").append(o.optString("word"));
                        if (!o.optString("note").isEmpty()) sb.append(": ").append(o.optString("note"));
                        sb.append("\n");
                    }
                    Intent in = new Intent(Intent.ACTION_SEND);
                    in.setType("text/plain");
                    in.putExtra(Intent.EXTRA_TEXT, sb.toString());
                    startActivity(Intent.createChooser(in, "Compartir vocabulario"));
                })
                .setNegativeButton("Cerrar", null).show();
    }

    // ---------- v1.7: herramientas de estudio offline ----------
    private String currentChapterText() {
        if (current == null || isPageFormat(current) || chapterTexts.isEmpty()) return "";
        int u = Math.max(0, Math.min(unit, chapterTexts.size() - 1));
        return chapterTexts.get(u);
    }
    private void studyToolsDialog() {
        boolean inBook = current != null && !isPageFormat(current) && !chapterTexts.isEmpty();
        String[] opts = {
            inBook ? "🧠 Resumen del capítulo actual" : "🧠 Resumen del capítulo (abre un libro de texto)",
            inBook ? "🔑 Palabras clave y tiempo del capítulo" : "🔑 Palabras clave (abre un libro de texto)",
            inBook ? "🏁 Plan para terminar este libro" : "🏁 Plan para terminar (abre un libro de texto)",
            "🃏 Repasar vocabulario con tarjetas",
            "📚 Diccionario offline personal (buscar / pegar)",
            "📝 Mi vocabulario"
        };
        dlg().setTitle("🧠 Herramientas de estudio")
                .setItems(opts, (d, i) -> {
                    if (i == 0) chapterSummaryDialog();
                    else if (i == 1) chapterKeywordsDialog();
                    else if (i == 2) finishPlanDialog();
                    else if (i == 3) flashcardDialog(-1);
                    else if (i == 4) offlineDictionaryDialog();
                    else showVocabulary();
                }).show();
    }
    private void chapterSummaryDialog() {
        String text = currentChapterText();
        if (text.trim().length() < 200) {
            toast("Abre un capítulo con texto para resumirlo sin conexión");
            return;
        }
        String title = unit >= 0 && unit < chapterTitles.size() ? chapterTitles.get(unit) : "Capítulo";
        String summary = ReadingTools.extractiveSummary(text, 6);
        if (summary.isEmpty()) { toast("Este capítulo no trae frases resumibles"); return; }
        List<String> keys = ReadingTools.keywords(text, 10);
        int wpm = Math.max(60, prefs.getInt("wordsPerMinute", 200));
        String msg = "Resumen extractivo offline: frases reales elegidas del capítulo, sin inventar texto.\n\n"
                + summary
                + (keys.isEmpty() ? "" : "\n\n🔑 " + ReadingTools.join(keys, " · "))
                + "\n\n⏱ Capítulo: " + ReadingTools.wordCount(text) + " palabras · unos "
                + ReadingTools.readingMinutes(text, wpm) + " min a " + wpm + " palabras/min.";
        TextView body = tv(msg, 15, theme().text, false);
        body.setTextIsSelectable(true); body.setPadding(dp(18), dp(10), dp(18), dp(18));
        ScrollView sv = new ScrollView(this); sv.addView(body);
        dlg().setTitle("🧠 " + title).setView(sv)
                .setPositiveButton("Compartir resumen", (d, i) -> {
                    Intent in = new Intent(Intent.ACTION_SEND);
                    in.setType("text/plain");
                    in.putExtra(Intent.EXTRA_SUBJECT, "Resumen — " + current.title);
                    in.putExtra(Intent.EXTRA_TEXT, current.title + " · " + title + "\n\n" + summary);
                    startActivity(Intent.createChooser(in, "Compartir resumen"));
                })
                .setNeutralButton("Guardar como subrayado", (d, i) -> {
                    Highlight h = new Highlight();
                    h.bookId = current.id; h.unit = unit;
                    h.text = summary.length() > 900 ? summary.substring(0, 900) : summary;
                    h.note = "Resumen extractivo offline del capítulo";
                    h.category = "Resumen"; h.color = "Verde"; h.style = "Fondo";
                    highlights.add(h); saveData();
                    toast("✓ Resumen guardado en subrayados");
                })
                .setNegativeButton("Cerrar", null).show();
    }
    private void chapterKeywordsDialog() {
        String text = currentChapterText();
        if (text.trim().length() < 100) { toast("Abre un capítulo con texto primero"); return; }
        List<String> keys = ReadingTools.keywords(text, 18);
        int wpm = Math.max(60, prefs.getInt("wordsPerMinute", 200));
        StringBuilder all = new StringBuilder();
        for (String c : chapterTexts) all.append(c).append('\n');
        String msg = "Palabras clave del capítulo:\n"
                + (keys.isEmpty() ? "(sin palabras repetidas suficientes)" : ReadingTools.join(keys, "\n"))
                + "\n\n⏱ Capítulo: " + ReadingTools.wordCount(text) + " palabras · "
                + ReadingTools.readingMinutes(text, wpm) + " min"
                + "\n⏱ Libro completo: " + ReadingTools.wordCount(all.toString()) + " palabras · "
                + ReadingTools.readingMinutes(all.toString(), wpm) + " min a " + wpm + " palabras/min.";
        dlg().setTitle("🔑 Palabras clave y tiempo")
                .setMessage(msg).setPositiveButton("Cerrar", null).show();
    }
    private void finishPlanDialog() {
        if (current == null || isPageFormat(current) || chapterTexts.isEmpty()) {
            toast("Abre un libro de texto para calcular tu plan");
            return;
        }
        EditText days = input();
        days.setHint("¿En cuántos días quieres terminarlo? Ej. 7");
        days.setInputType(InputType.TYPE_CLASS_NUMBER);
        days.setText(String.valueOf(prefs.getInt("finishPlanDays", 7)));
        dlg().setTitle("🏁 Plan para terminar")
                .setView(days)
                .setPositiveButton("Calcular", (d, i) -> {
                    int n;
                    try { n = Integer.parseInt(days.getText().toString().trim()); }
                    catch (Exception e) { n = 7; }
                    n = Math.max(1, Math.min(365, n));
                    prefs.edit().putInt("finishPlanDays", n).apply();
                    int remainingWords = 0;
                    for (int c = Math.max(0, unit); c < chapterTexts.size(); c++) {
                        int w = ReadingTools.wordCount(chapterTexts.get(c));
                        if (c == unit) w = (int) Math.round(w * (1.0 - Math.max(0, Math.min(1, current.unitRatio))));
                        remainingWords += w;
                    }
                    int remainingUnits = Math.max(0, chapterTexts.size() - Math.max(0, unit));
                    int wpm = Math.max(60, prefs.getInt("wordsPerMinute", 200));
                    String plan = ReadingTools.finishPlan(remainingWords, remainingUnits, n, wpm, "capítulos");
                    dlg()
                            .setTitle("🏁 " + current.title).setMessage(plan)
                            .setPositiveButton("Compartir plan", (d2, j) -> {
                                Intent in = new Intent(Intent.ACTION_SEND);
                                in.setType("text/plain");
                                in.putExtra(Intent.EXTRA_TEXT, "Mi plan — " + current.title + "\n" + plan);
                                startActivity(Intent.createChooser(in, "Compartir plan"));
                            })
                            .setNegativeButton("Cerrar", null).show();
                })
                .setNegativeButton("Cancelar", null).show();
    }
    private void flashcardDialog(int avoid) {
        JSONArray a = vocabulary();
        if (a.length() == 0) {
            toast("Guarda palabras en Mi vocabulario para repasarlas con tarjetas");
            return;
        }
        int[] seen = new int[a.length()], wrong = new int[a.length()];
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) { seen[i] = o.optInt("seen", 0); wrong[i] = o.optInt("wrong", 0); }
        }
        int idx = ReadingTools.nextFlashcard(a.length(), seen, wrong, avoid);
        JSONObject o = a.optJSONObject(idx);
        if (o == null) return;
        String answer = (o.optString("note").isEmpty() ? "(sin nota tuya)" : o.optString("note"))
                + (o.optString("context").isEmpty() ? "" : "\n\n«" + o.optString("context") + "»")
                + (o.optString("book").isEmpty() ? "" : "\n— " + o.optString("book"));
        dlg()
                .setTitle("🃏 Tarjeta " + (idx + 1) + "/" + a.length())
                .setMessage("¿Qué significa?\n\n" + o.optString("word"))
                .setPositiveButton("Ver respuesta", (d, i) ->
                    dlg()
                            .setTitle("🃏 " + o.optString("word")).setMessage(answer)
                            .setPositiveButton("✓ La sabía", (d2, j) -> {
                                try { o.put("seen", o.optInt("seen", 0) + 1); } catch (Exception ignored) { }
                                saveVocabulary(a); flashcardDialog(idx);
                            })
                            .setNegativeButton("✗ Repasar más", (d2, j) -> {
                                try {
                                    o.put("seen", o.optInt("seen", 0) + 1);
                                    o.put("wrong", o.optInt("wrong", 0) + 1);
                                } catch (Exception ignored) { }
                                saveVocabulary(a); flashcardDialog(idx);
                            })
                            .setNeutralButton("Cerrar", null).show())
                .setNegativeButton("Cerrar", null).show();
    }
    private void offlineDictionaryDialog() {
        String raw = prefs.getString("offlineDict", "");
        Map<String, String> dict = ReadingTools.parseDictionary(raw, 20000);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(8), dp(18), dp(8));
        box.addView(tv("Diccionario tuyo sin conexión: " + dict.size() + " entradas guardadas.\n"
                + "Pega líneas como: palabra: definición  (también palabra<TAB>definición). "
                + "Se guarda solo en tu teléfono.", 13, theme().muted, false));
        EditText query = input(); query.setHint("Buscar palabra…");
        box.addView(query, lpMatch());
        TextView result = tv("", 15, theme().text, false);
        result.setTextIsSelectable(true);
        box.addView(result, lpMatch());
        EditText paste = input();
        paste.setHint("Pegar diccionario nuevo (reemplaza el anterior)");
        paste.setMinLines(4);
        box.addView(paste, lpMatch());
        query.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable e) {
                List<String> hits = ReadingTools.searchDictionary(dict, e.toString(), 12);
                result.setText(e.toString().trim().isEmpty() ? ""
                        : hits.isEmpty() ? "Sin resultados en tu diccionario offline."
                        : ReadingTools.join(hits, "\n\n"));
            }
        });
        ScrollView sv = new ScrollView(this); sv.addView(box);
        dlg().setTitle("📚 Diccionario offline personal")
                .setView(sv)
                .setPositiveButton("Guardar diccionario pegado", (d, i) -> {
                    String next = paste.getText().toString();
                    Map<String, String> parsed = ReadingTools.parseDictionary(next, 20000);
                    if (parsed.isEmpty()) { toast("No se reconoció ninguna línea palabra: definición"); return; }
                    if (next.length() > 1500000) { toast("Diccionario demasiado grande para guardar aquí"); return; }
                    prefs.edit().putString("offlineDict", next).apply();
                    toast("✓ Diccionario offline guardado: " + parsed.size() + " entradas");
                })
                .setNeutralButton("Borrar diccionario", (d, i) -> {
                    prefs.edit().remove("offlineDict").apply();
                    toast("Diccionario offline borrado");
                })
                .setNegativeButton("Cerrar", null).show();
    }

    // Exportar/importar personalización (sin PIN ni datos de libros).
    private static final String[] STYLE_KEYS = {
        "theme", "customTheme", "customBg", "customSurface", "customText", "customAccent",
        "accentPreset", "cardRadius", "shelfStyle", "bgTexture", "libraryStyle", "gridCols",
        "coverSize", "showAuthor", "showProgress", "showFormat", "showRating", "fontSize",
        "lineSpacing", "margin", "fontFamily", "textAlign", "letterSpacing", "boldText",
        "textOpacity", "warmFilter", "brightness", "tapZones", "tapLeft", "tapCenter", "tapRight",
        "pageAnim", "focusMode", "hyphenation", "volumeKeys", "autoNight", "einkMode",
        "showClock", "showBattery", "showRemaining", "breakReminderMin", "wordsPerMinute"
    };
    private void exportPersonalization() {
        try {
            JSONObject root = new JSONObject();
            root.put("app", "Tu Libro Flow");
            root.put("kind", "personalizacion");
            root.put("version", 1);
            JSONObject pr = new JSONObject();
            for (String k : STYLE_KEYS) if (prefs.contains(k)) pr.put(k, prefs.getAll().get(k));
            root.put("prefs", pr);
            Intent in = new Intent(Intent.ACTION_SEND);
            in.setType("text/plain");
            in.putExtra(Intent.EXTRA_SUBJECT, "Mi personalización — Tu Libro Flow");
            in.putExtra(Intent.EXTRA_TEXT, root.toString(2));
            startActivity(Intent.createChooser(in, "Exportar personalización"));
        } catch (Exception e) { toast("No se pudo exportar"); }
    }
    private void importPersonalization() {
        EditText input = input();
        input.setHint("Pega aquí el texto de personalización exportado");
        input.setMinLines(5);
        dlg().setTitle("↙ Importar personalización").setView(input)
                .setPositiveButton("Importar", (d, i) -> {
                    try {
                        JSONObject root = new JSONObject(input.getText().toString());
                        JSONObject pr = root.optJSONObject("prefs");
                        if (pr == null) throw new Exception("sin prefs");
                        SharedPreferences.Editor e = prefs.edit();
                        int count = 0;
                        for (String k : STYLE_KEYS) {
                            if (!pr.has(k)) continue;
                            Object v = pr.get(k);
                            if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
                            else if (v instanceof Number) e.putInt(k, ((Number) v).intValue());
                            else continue;
                            count++;
                        }
                        e.apply();
                        toast("✓ Personalización importada (" + count + " ajustes)");
                        showLibrary();
                    } catch (Exception e) { toast("Texto no válido: pega la personalización completa"); }
                }).setNegativeButton("Cancelar", null).show();
    }

    private void libraryMenu(View anchor) {
        PopupMenu pm = new PopupMenu(new ContextThemeWrapper(this, dialogThemeRes()), anchor);
        pm.getMenu().add("🔎 Escanear libros ahora");
        pm.getMenu().add("⚙ Opciones y ajustes");
        pm.getMenu().add("🎨 Tema: " + theme().name);
        pm.getMenu().add("↕ Ordenar biblioteca");
        pm.getMenu().add("📊 Estadísticas");
        pm.getMenu().add("🔖 Todos los marcadores");
        pm.getMenu().add("💾 Exportar respaldo (progreso y marcadores)");
        pm.getMenu().add("📥 Importar respaldo");
        pm.getMenu().add("🗜 Respaldo completo ZIP (con libros)");
        pm.getMenu().add("📦 Importar respaldo completo ZIP");
        pm.getMenu().add("🖍 Subrayados y notas");
        pm.getMenu().add("🌐 Catálogos OPDS");
        pm.getMenu().add("☁ Sincronizar por WebDAV");
        pm.getMenu().add("🔍 Buscar en todos los libros");
        pm.getMenu().add("🧹 Detectar duplicados");
        pm.getMenu().add("🎨 Tema personalizado");
        pm.getMenu().add("🎛 Perfiles de lectura");
        pm.getMenu().add("📝 Mi vocabulario");
        pm.getMenu().add("🧠 Herramientas de estudio");
        pm.getMenu().add("↗ Exportar personalización");
        pm.getMenu().add("ℹ Acerca de");
        pm.setOnMenuItemClickListener(item -> {
            String s = item.getTitle().toString();
            if (s.startsWith("🔎")) scanLibrary(true);
            else if (s.startsWith("⚙")) libraryOptions();
            else if (s.equals("🎨 Tema personalizado")) customThemeDialog();
            else if (s.startsWith("🎨")) pickTheme(() -> showLibrary());
            else if (s.startsWith("↕")) pickSort();
            else if (s.startsWith("📊")) showStats();
            else if (s.startsWith("🔖")) allBookmarks();
            else if (s.startsWith("💾")) exportBackup();
            else if (s.startsWith("📥")) importBackupPick();
            else if (s.startsWith("🗜")) exportFullZip();
            else if (s.startsWith("📦")) importFullZipPick();
            else if (s.startsWith("🖍")) allHighlights();
            else if (s.startsWith("🌐")) opdsDialog();
            else if (s.startsWith("☁")) webdavDialog();
            else if (s.startsWith("🔍")) searchAllBooks();
            else if (s.startsWith("🧹")) showDuplicates();
            else if (s.startsWith("🎛")) pickReadingProfile(false);
            else if (s.startsWith("📝")) showVocabulary();
            else if (s.startsWith("🧠")) studyToolsDialog();
            else if (s.startsWith("↗")) exportPersonalization();
            else about();
            return true;
        });
        pm.show();
    }

    private void pickTheme(Runnable after) {
        String[] names = new String[THEMES.length];
        for (int i = 0; i < THEMES.length; i++)
            names[i] = (i == prefs.getInt("theme", 0) ? "✓ " : "") + THEMES[i].name;
        dlg().setTitle("Tema de lectura").setItems(names, (d, i) -> {
            prefs.edit().putInt("theme", i).putBoolean("customTheme", false).putBoolean("einkMode", i == THEME_EINK).apply();
            after.run();
        }).show();
    }

    private void pickSort() {
        String[] opts = {"Recientes primero", "Título A-Z", "Autor A-Z", "Mayor progreso", "Mayor tamaño", "Fecha agregado"};
        dlg().setTitle("Ordenar por").setItems(opts, (d, i) -> {
            sortMode = i;
            prefs.edit().putInt("sort", i).apply();
            showLibrary();
        }).show();
    }

    private void showStats() {
        int epub = 0, pdf = 0, txt = 0, cbz = 0, fav = 0, fin = 0, comic = 0, other = 0;
        int visibleCount = 0, rated = 0, ratingSum = 0;
        long time = 0, size = 0;
        for (Book b : books) {
            if (b.hidden && !privateUnlocked) continue;
            visibleCount++;
            if (b.rating > 0) { rated++; ratingSum += b.rating; }
            switch (b.format) { case "EPUB": epub++; break; case "PDF": pdf++; break;
                case "CBZ": cbz++; break; case "CBR": comic++; break;
                case "TXT": txt++; break; default: other++; }
            if (b.favorite) fav++;
            if (b.finished) fin++;
            time += b.readingMillis; size += b.size;
        }
        StringBuilder week = new StringBuilder();
        java.util.Calendar cal = java.util.Calendar.getInstance();
        SimpleDateFormat dayFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        SimpleDateFormat labelFmt = new SimpleDateFormat("EEE", new Locale("es", "MX"));
        for (int d = 6; d >= 0; d--) {
            java.util.Calendar c = (java.util.Calendar) cal.clone();
            c.add(java.util.Calendar.DAY_OF_YEAR, -d);
            long ms = prefs.getLong("readMs_" + dayFmt.format(c.getTime()), 0);
            int blocks = (int) Math.min(10, ms / 60000 / Math.max(1, prefs.getInt("dailyGoalMin", 20) / 10));
            week.append("\n").append(labelFmt.format(c.getTime())).append(" ");
            for (int i = 0; i < 10; i++) week.append(i < blocks ? "█" : "░");
            week.append(" ").append(ms / 60000).append(" min");
        }
        int streak = 0;
        java.util.Set<String> daysSet = prefs.getStringSet("readingDays", new HashSet<>());
        java.util.Calendar sc = java.util.Calendar.getInstance();
        if (!daysSet.contains(dayFmt.format(sc.getTime()))) sc.add(java.util.Calendar.DAY_OF_YEAR, -1);
        while (daysSet.contains(dayFmt.format(sc.getTime()))) {
            streak++;
            sc.add(java.util.Calendar.DAY_OF_YEAR, -1);
        }
        long weekMs = 0, bestMs = 0;
        for (int d = 0; d < 7; d++) {
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.add(java.util.Calendar.DAY_OF_YEAR, -d);
            long ms = prefs.getLong("readMs_" + dayFmt.format(c.getTime()), 0);
            weekMs += ms; bestMs = Math.max(bestMs, ms);
        }
        String msg = "Libros: " + visibleCount + "  (EPUB " + epub + " · PDF " + pdf + " · TXT " + txt + " · CBZ " + cbz + " · CBR " + comic + " · otros " + other + ")"
                + "\nFavoritos: " + fav + " · Terminados: " + fin
                + (rated > 0 ? "\nCalificación media: " + String.format(Locale.ROOT, "%.1f", ratingSum * 1.0 / rated) + " ★ (" + rated + " libros)" : "")
                + "\nMarcadores: " + bookmarks.size()
                + "\nTiempo total de lectura: " + humanTime(time)
                + "\nRacha actual: " + streak + " día(s) · Promedio 7 días: " + (weekMs / 7 / 60000)
                + " min/día · Mejor día: " + (bestMs / 60000) + " min"
                + "\nSubrayados: " + highlights.size() + " · Vocabulario: " + vocabulary().length() + " palabras"
                + "\nDías de lectura registrados: " + prefs.getStringSet("readingDays", new HashSet<>()).size()
                + " · Meta diaria: " + prefs.getInt("dailyGoalMin", 20) + " min"
                + "\nEspacio usado por libros: " + humanSize(size)
                + "\n\nÚltimos 7 días:" + week;
        dlg().setTitle("📊 Estadísticas").setMessage(msg)
                .setPositiveButton("Cerrar", null).show();
    }

    private void about() {
        dlg().setTitle("Tu Libro Flow v" + appVersion())
                .setMessage("Lector propio de Brandon Alberto Mendoza Morales (zakponeck).\n"
                        + "Contacto: vargvikernes05@gmail.com\n\n"
                        + "Lee EPUB, PDF, TXT, CBZ/CBR (RAR5), DOCX, ODT, RTF y MOBI sin conexión, con biblioteca Material 3, modo E-Ink, OPDS, WebDAV, perfiles y ajustes por libro, privados con PIN, vocabulario, temas, "
                        + "marcadores, búsqueda en todos los libros y lectura en voz alta con controles MediaSession.\n\n"
                        + "Código original; no copia código ni recursos de Moon+ Reader.")
                .setPositiveButton("Cerrar", null).show();
    }

    // ---------- Importar ----------
    private void pickBooks() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                "application/epub+zip", "application/pdf", "text/plain",
                "application/x-cbz", "application/vnd.comicbook+zip", "application/x-cbr", "application/vnd.comicbook-rar",
                "application/vnd.rar", "application/x-rar-compressed", "application/zip",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.oasis.opendocument.text", "application/rtf", "application/x-mobipocket-ebook",
                "application/x-fictionbook+xml", "text/html", "text/markdown"});
        startActivityForResult(i, REQ_IMPORT);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        if (req == REQ_IMPORT) {
            List<Uri> uris = new ArrayList<>();
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++)
                    uris.add(data.getClipData().getItemAt(i).getUri());
            } else if (data.getData() != null) uris.add(data.getData());
            if (!uris.isEmpty()) importUris(uris, false);
        } else if (req == REQ_EXPORT && data.getData() != null) {
            writeBackup(data.getData());
        } else if (req == REQ_BACKUP && data.getData() != null) {
            readBackup(data.getData());
        } else if (req == REQ_COVER && data.getData() != null && coverTarget != null) {
            applyPickedCover(data.getData());
        } else if (req == REQ_ZIP_EXPORT && data.getData() != null) {
            writeFullZip(data.getData());
        } else if (req == REQ_ZIP_IMPORT && data.getData() != null) {
            readFullZip(data.getData());
        } else if (req == REQ_FONT && data.getData() != null) {
            importFont(data.getData());
        } else if (req == REQ_TREE && data.getData() != null) {
            Uri tree = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) { }
            prefs.edit().putString("scanTreeUri", tree.toString()).putBoolean("autoScan", true).apply();
            toast("✓ Carpeta guardada: la escanearé al iniciar");
            scanLibrary(true);
        }
    }

    private String displayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0 && c.getString(idx) != null) return c.getString(idx);
            }
        } catch (Exception ignored) { }
        String p = uri.getLastPathSegment();
        return p == null ? "libro" : p;
    }

    private void importUris(List<Uri> uris, boolean openAfter) {
        toast("Importando " + uris.size() + " libro(s)…");
        new Thread(() -> {
            int ok = 0; StringBuilder errors = new StringBuilder();
            Book last = null;
            for (Uri uri : uris) {
                try { last = importOne(uri); ok++; }
                catch (Exception e) { errors.append("\n• ").append(displayName(uri)).append(": ").append(e.getMessage()); }
            }
            final int okF = ok; final Book lastF = last; final String err = errors.toString();
            handler.post(() -> {
                if (destruida || isFinishing()) { saveData(); return; }
                saveData();
                if (openAfter && lastF != null && okF == 1) openBook(lastF);
                else {
                    showLibrary();
                    toast(okF > 0 ? "✓ " + okF + " libro(s) agregados a tu biblioteca" : "No se pudo importar");
                    if (!err.isEmpty())
                        dlg().setTitle("Algunos no se pudieron importar")
                                .setMessage(err.trim()).setPositiveButton("Cerrar", null).show();
                }
            });
        }).start();
    }

    private Book importOne(Uri uri) throws Exception {
        String name = displayName(uri);
        String lower = name.toLowerCase(Locale.ROOT);
        String format;
        if (lower.endsWith(".epub")) format = "EPUB";
        else if (lower.endsWith(".pdf")) format = "PDF";
        else if (lower.endsWith(".cbz")) format = "CBZ";
        else if (lower.endsWith(".cbr") || lower.endsWith(".rar")) format = "CBR";
        else if (lower.endsWith(".docx")) format = "DOCX";
        else if (lower.endsWith(".odt")) format = "ODT";
        else if (lower.endsWith(".rtf")) format = "RTF";
        else if (lower.endsWith(".mobi") || lower.endsWith(".azw")) format = "MOBI";
        else if (lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".fb2") || lower.endsWith(".html") || lower.endsWith(".htm")) format = "TXT";
        else if (lower.endsWith(".zip")) return importZipBooks(uri);
        else {
            String mime = getContentResolver().getType(uri);
            if ("application/pdf".equals(mime)) format = "PDF";
            else if ("application/epub+zip".equals(mime)) format = "EPUB";
            else if (mime != null && mime.startsWith("text/")) format = "TXT";
            else throw new Exception("formato no soportado (usa EPUB, PDF, TXT, CBZ/CBR, DOCX, ODT, RTF, MOBI, FB2, HTML o ZIP con libros)");
        }
        Book b = new Book();
        b.format = format;
        b.title = name.replaceAll("(?i)\\.(epub|pdf|txt|md|cbz|cbr|rar|docx|odt|rtf|mobi|azw|fb2|html|htm)$", "").replace('_', ' ');
        b.fileName = b.id + "." + format.toLowerCase(Locale.ROOT);
        File dest = bookFile(b);
        long total = 0;
        try (InputStream in = getContentResolver().openInputStream(uri);
             OutputStream out = new FileOutputStream(dest)) {
            if (in == null) throw new Exception("no se pudo abrir el archivo");
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) { out.write(buf, 0, n); total += n; }
        }
        b.size = total;
        try { extractMetadata(b); } catch (Exception ignored) { }
        books.add(0, b);
        return b;
    }

    private void extractMetadata(Book b) throws Exception {
        File f = bookFile(b);
        switch (b.format) {
            case "EPUB": {
                ParsedEpub p = parseEpub(f, false);
                if (!p.title.isEmpty()) b.title = p.title;
                b.author = p.author;
                b.totalUnits = p.chapterHrefs.size();
                if (p.coverBytes != null) saveCover(b, p.coverBytes);
                break;
            }
            case "CBZ":
            case "CBR": {
                List<String> imgs = comicImages(b, f);
                b.totalUnits = imgs.size();
                if (!imgs.isEmpty()) {
                    byte[] bytes = readComicEntry(b, f, imgs.get(0), 8 * 1024 * 1024);
                    if (bytes != null) saveCover(b, bytes);
                }
                break;
            }
            case "PDF": {
                ParcelFileDescriptor fd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
                PdfRenderer r = new PdfRenderer(fd);
                b.totalUnits = r.getPageCount();
                if (r.getPageCount() > 0) {
                    PdfRenderer.Page page = r.openPage(0);
                    int w = 360, h = Math.max(1, w * page.getHeight() / Math.max(1, page.getWidth()));
                    Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    bmp.eraseColor(Color.WHITE);
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    page.close();
                    File cf = new File(coversDir(), b.id + ".jpg");
                    try (OutputStream out = new FileOutputStream(cf)) {
                        bmp.compress(Bitmap.CompressFormat.JPEG, 85, out);
                    }
                    b.coverName = cf.getName();
                    bmp.recycle();
                }
                r.close(); fd.close();
                break;
            }
            default: {
                List<String[]> ch = parseTxt(f);
                b.totalUnits = ch.size();
            }
        }
    }

    private void saveCover(Book b, byte[] bytes) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
            int sample = 1;
            // Ancho y alto: una portada altísima no debe decodificarse entera.
            while (o.outWidth / (sample * 2) >= 480 || o.outHeight / (sample * 2) >= 720) sample *= 2;
            o.inJustDecodeBounds = false; o.inSampleSize = sample;
            Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
            if (bmp == null) return;
            int maxW = 480;
            if (bmp.getWidth() > maxW) {
                int h = Math.max(1, bmp.getHeight() * maxW / bmp.getWidth());
                bmp = Bitmap.createScaledBitmap(bmp, maxW, h, true);
            }
            File cf = new File(coversDir(), b.id + ".jpg");
            try (OutputStream out = new FileOutputStream(cf)) {
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, out);
            }
            b.coverName = cf.getName();
        } catch (Exception ignored) { }
    }

    private Bitmap decodeSampled(File f, int reqW, int reqH) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), o);
            int sample = 1;
            while (o.outWidth / (sample * 2) >= reqW && o.outHeight / (sample * 2) >= reqH) sample *= 2;
            o.inJustDecodeBounds = false; o.inSampleSize = sample;
            // E-Ink / poca RAM: RGB_565 usa la mitad de memoria por portada.
            if (eink() || lowRam()) o.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
        } catch (Exception e) { return null; }
    }

    private void createSampleBook() {
        try {
            Book b = new Book();
            b.format = "TXT";
            b.title = "Libro de ejemplo";
            b.author = "Tu Libro Flow";
            b.fileName = b.id + ".txt";
            String text = "Capítulo 1. Bienvenido\n\n"
                    + "Este es un libro de ejemplo para probar Tu Libro Flow. "
                    + "Toca «＋ Importar libros» en la biblioteca para agregar tus EPUB, PDF, TXT y CBZ.\n\n"
                    + "En el lector puedes cambiar el tema, el tamaño de letra, el interlineado y los márgenes con el botón Aa. "
                    + "Con 🔖 guardas marcadores, con ☰ saltas entre capítulos, con 🔍 buscas palabras dentro del libro "
                    + "y con 🔊 la app te lee en voz alta.\n\n"
                    + "Capítulo 2. Temas y comodidad\n\n"
                    + "Hay temas claro, sepia, papel, oscuro, AMOLED, verde descanso, azul noche y dorado. "
                    + "El tema AMOLED es negro puro y ahorra batería en pantallas OLED.\n\n"
                    + "Tu progreso se guarda solo: al volver, el libro abre donde ibas y la biblioteca muestra "
                    + "«Continuar leyendo» con tu porcentaje.\n\n"
                    + "Capítulo 3. Cómics y PDF\n\n"
                    + "Los CBZ se leen página por página, con zoom de pellizco y modo derecha a izquierda para manga. "
                    + "Los PDF se muestran tal cual, página por página, también con zoom y marcadores.\n\n"
                    + "¡Feliz lectura, Brandon!\n";
            writeTextFile(bookFile(b), text);
            b.size = bookFile(b).length();
            b.totalUnits = 3;
            books.add(0, b);
            saveData();
            showLibrary();
            toast("✓ Libro de ejemplo creado");
        } catch (Exception e) { toast("No se pudo crear: " + e.getMessage()); }
    }

    // ---------- Parsers ----------
    static class ParsedEpub {
        String title = "", author = "";
        List<String> chapterHrefs = new ArrayList<>();
        List<String> chapterTitles = new ArrayList<>();
        List<String> chapterTexts = new ArrayList<>();
        List<String> chapterHtmls = new ArrayList<>();
        byte[] coverBytes = null;
    }

    /**
     * Lee hasta maxBytes; si la entrada es mayor devuelve null SIN
     * truncar. Antes varias rutas cortaban en silencio al llegar al
     * tope y seguían con medio capítulo, media imagen o medio JSON,
     * que luego fallaba como si el archivo estuviera dañado.
     */
    private byte[] readCapped(InputStream in, int maxBytes) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[65536]; int n;
        while ((n = in.read(buf)) > 0) {
            if (out.size() + n > maxBytes) return null;
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private byte[] readZipEntry(File zip, String entry, int maxBytes) {
        try (ZipFile zf = new ZipFile(zip)) {
            ZipEntry e = zf.getEntry(entry);
            if (e == null) return null;
            try (InputStream in = zf.getInputStream(e)) {
                return readCapped(in, maxBytes);
            }
        } catch (Exception e) { return null; }
    }

    private String zipText(ZipFile zf, String entry) {
        try {
            ZipEntry e = zf.getEntry(entry);
            if (e == null) return null;
            try (InputStream in = zf.getInputStream(e)) {
                // Capítulo mayor de 24 MB: null, no renderizar a medias.
                byte[] bytes = readCapped(in, 24 * 1024 * 1024);
                return bytes == null ? null : new String(bytes, StandardCharsets.UTF_8);
            }
        } catch (Exception e) { return null; }
    }

    private ParsedEpub parseEpub(File f, boolean withText) throws Exception {
        ParsedEpub p = new ParsedEpub();
        try (ZipFile zf = new ZipFile(f)) {
            String container = zipText(zf, "META-INF/container.xml");
            String opfPath = null;
            if (container != null) {
                Matcher m = Pattern.compile("full-path\\s*=\\s*\"([^\"]+)\"").matcher(container);
                if (m.find()) opfPath = m.group(1);
            }
            if (opfPath == null) {
                java.util.Enumeration<? extends ZipEntry> en = zf.entries();
                while (en.hasMoreElements()) {
                    String n = en.nextElement().getName();
                    if (n.toLowerCase(Locale.ROOT).endsWith(".opf")) { opfPath = n; break; }
                }
            }
            if (opfPath == null) throw new Exception("EPUB sin índice OPF");
            String opf = zipText(zf, opfPath);
            if (opf == null) throw new Exception("EPUB dañado");
            String base = opfPath.contains("/") ? opfPath.substring(0, opfPath.lastIndexOf('/') + 1) : "";

            Matcher mt = Pattern.compile("<dc:title[^>]*>(.*?)</dc:title>", Pattern.DOTALL).matcher(opf);
            if (mt.find()) p.title = cleanXml(mt.group(1)).trim();
            Matcher ma = Pattern.compile("<dc:creator[^>]*>(.*?)</dc:creator>", Pattern.DOTALL).matcher(opf);
            if (ma.find()) p.author = cleanXml(ma.group(1)).trim();

            Map<String, String> manifest = new HashMap<>();
            Map<String, String> manifestType = new HashMap<>();
            Matcher mi = Pattern.compile("<item\\s+([^>]*?)/?>").matcher(opf);
            while (mi.find()) {
                String attrs = mi.group(1);
                String id = attr(attrs, "id"), href = attr(attrs, "href"), type = attr(attrs, "media-type");
                if (id != null && href != null) {
                    manifest.put(id, href);
                    manifestType.put(id, type == null ? "" : type);
                }
            }
            // Portada
            String coverId = null;
            Matcher mc = Pattern.compile("<meta\\s+name\\s*=\\s*\"cover\"\\s+content\\s*=\\s*\"([^\"]+)\"").matcher(opf);
            if (mc.find()) coverId = mc.group(1);
            if (coverId == null) {
                for (Map.Entry<String, String> e : manifest.entrySet()) {
                    String href = e.getValue().toLowerCase(Locale.ROOT);
                    if (href.contains("cover") && isImage(href)) { coverId = e.getKey(); break; }
                }
            }
            if (coverId != null && manifest.containsKey(coverId)) {
                String entry = resolvePath(base, manifest.get(coverId));
                ZipEntry ze = zf.getEntry(entry);
                if (ze != null) {
                    try (InputStream in = zf.getInputStream(ze)) {
                        // Portada mayor de 8 MB: sin portada, no una imagen cortada.
                        p.coverBytes = readCapped(in, 8 * 1024 * 1024);
                    }
                }
            }
            // Spine
            Matcher ms = Pattern.compile("<itemref\\s+([^>]*?)/?>").matcher(opf);
            int idx = 0;
            while (ms.find()) {
                String idref = attr(ms.group(1), "idref");
                if (idref == null || !manifest.containsKey(idref)) continue;
                String href = manifest.get(idref);
                String type = manifestType.getOrDefault(idref, "");
                if (!type.contains("html") && !href.toLowerCase(Locale.ROOT).matches(".*\\.(x?html?|xml)$")) continue;
                String entry = resolvePath(base, href);
                p.chapterHrefs.add(entry);
                idx++;
                if (withText) {
                    String html = zipText(zf, entry);
                    String text = html == null ? "" : htmlToText(html);
                    String title = firstHeading(html);
                    p.chapterTitles.add(title.isEmpty() ? "Capítulo " + idx : title);
                    p.chapterTexts.add(text.isEmpty() ? "(capítulo sin texto)" : text);
                    p.chapterHtmls.add(html == null ? "" : html);
                }
            }
            if (p.chapterHrefs.isEmpty()) throw new Exception("EPUB sin capítulos legibles");
        }
        return p;
    }

    private String attr(String attrs, String name) {
        Matcher m = Pattern.compile(name + "\\s*=\\s*\"([^\"]*)\"").matcher(attrs);
        if (m.find()) return m.group(1);
        m = Pattern.compile(name + "\\s*=\\s*'([^']*)'").matcher(attrs);
        return m.find() ? m.group(1) : null;
    }

    private String resolvePath(String base, String href) {
        try { href = java.net.URLDecoder.decode(href, "UTF-8"); } catch (Exception ignored) { }
        href = href.split("#")[0];
        String path = href.startsWith("/") ? href.substring(1) : base + href;
        // Normaliza ../
        List<String> parts = new ArrayList<>();
        for (String seg : path.split("/")) {
            if (seg.equals("..")) { if (!parts.isEmpty()) parts.remove(parts.size() - 1); }
            else if (!seg.equals(".") && !seg.isEmpty()) parts.add(seg);
        }
        return joinParts(parts, "/");
    }

    private boolean isImage(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png")
                || n.endsWith(".webp") || n.endsWith(".gif") || n.endsWith(".bmp");
    }

    private String cleanXml(String s) {
        return decodeEntities(s.replaceAll("<[^>]+>", " ")).replaceAll("\\s+", " ");
    }

    private String firstHeading(String html) {
        if (html == null) return "";
        Matcher m = Pattern.compile("<h[1-3][^>]*>(.*?)</h[1-3]>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE).matcher(html);
        if (m.find()) {
            String t = cleanXml(m.group(1)).trim();
            if (t.length() > 80) t = t.substring(0, 80);
            return t;
        }
        m = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE).matcher(html);
        if (m.find()) {
            String t = cleanXml(m.group(1)).trim();
            if (t.length() > 80) t = t.substring(0, 80);
            return t;
        }
        return "";
    }

    private String htmlToText(String html) {
        String s = html;
        s = Pattern.compile("<(script|style)[^>]*>.*?</\\1>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE).matcher(s).replaceAll(" ");
        s = Pattern.compile("<br\\s*/?>", Pattern.CASE_INSENSITIVE).matcher(s).replaceAll("\n");
        s = Pattern.compile("</(p|div|h[1-6]|li|blockquote|tr)>", Pattern.CASE_INSENSITIVE).matcher(s).replaceAll("\n\n");
        s = s.replaceAll("<[^>]+>", "");
        s = decodeEntities(s);
        s = s.replaceAll("[ \\t\\x0B\\f]+", " ");
        s = s.replaceAll("\\n[ ]+", "\n");
        s = s.replaceAll("\\n{3,}", "\n\n");
        return s.trim();
    }

    private String decodeEntities(String s) { return HtmlEntities.decode(s); }

    private List<String[]> parseTxt(File f) throws Exception {
        byte[] bytes;
        try (InputStream in = new FileInputStream(f)) {
            bytes = readCapped(in, 32 * 1024 * 1024);
            if (bytes == null)
                throw new Exception("archivo de texto demasiado grande (más de 32 MB)");
        }
        String text = specialText(bytes);
        if (text == null) try {
            text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                    .decode(java.nio.ByteBuffer.wrap(bytes)).toString();
        } catch (Exception e) {
            text = new String(bytes, Charset.forName("ISO-8859-1"));
        }
        text = text.replace("\r\n", "\n").replace('\r', '\n');
        if (text.trim().startsWith("<")) { // FB2 / HTML: quita etiquetas
            text = text.replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ");
            text = text.replaceAll("(?i)</(p|section|chapter|div|h[1-6]|li|tr)>", "\n\n");
            text = text.replaceAll("(?i)<br[^>]*>", "\n");
            text = decodeEntities(text.replaceAll("<[^>]+>", " "));
            text = text.replaceAll("[ \t]+", " ").replaceAll("\n{3,}", "\n\n");
        }
        List<String[]> chapters = new ArrayList<>();
        String[] lines = text.split("\n", -1);
        StringBuilder cur = new StringBuilder();
        String curTitle = "Inicio";
        Pattern heading = Pattern.compile("(?i)^\\s*(cap[ií]tulo|chapter|parte|libro)\\s+([0-9ivxlcdm]+|[a-záéíóúñ]+)\\b.*$");
        for (String line : lines) {
            String trimmed = line.trim();
            boolean isHeading = trimmed.length() > 0 && trimmed.length() < 90 && heading.matcher(trimmed).matches();
            if (isHeading && cur.length() > 200) {
                chapters.add(new String[]{curTitle, cur.toString().trim()});
                cur = new StringBuilder();
                curTitle = trimmed;
            }
            cur.append(line).append("\n");
            if (cur.length() > 24000) {
                chapters.add(new String[]{curTitle, cur.toString().trim()});
                cur = new StringBuilder();
                curTitle = "Continuación";
            }
        }
        if (cur.length() > 0 || chapters.isEmpty())
            chapters.add(new String[]{curTitle, cur.toString().trim()});
        return chapters;
    }

    private List<String> cbzImages(File f) throws Exception {
        List<String> imgs = new ArrayList<>();
        try (ZipFile zf = new ZipFile(f)) {
            java.util.Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                if (!e.isDirectory() && isImage(e.getName()) && !e.getName().contains("__MACOSX"))
                    imgs.add(e.getName());
            }
        }
        imgs.sort((a, b) -> naturalCompare(a, b));
        if (imgs.isEmpty()) throw new Exception("CBZ sin imágenes");
        return imgs;
    }

    private int naturalCompare(String a, String b) {
        int i = 0, j = 0;
        while (i < a.length() && j < b.length()) {
            char ca = a.charAt(i), cb = b.charAt(j);
            if (Character.isDigit(ca) && Character.isDigit(cb)) {
                int si = i, sj = j;
                while (i < a.length() && Character.isDigit(a.charAt(i))) i++;
                while (j < b.length() && Character.isDigit(b.charAt(j))) j++;
                String na = a.substring(si, i).replaceFirst("^0+", "");
                String nb = b.substring(sj, j).replaceFirst("^0+", "");
                if (na.length() != nb.length()) return na.length() - nb.length();
                int c = na.compareTo(nb);
                if (c != 0) return c;
            } else {
                int c = Character.toLowerCase(ca) - Character.toLowerCase(cb);
                if (c != 0) return c;
                i++; j++;
            }
        }
        return a.length() - b.length();
    }

    // ---------- Lector ----------
    private void openBook(Book b) {
        if (openingBook) { toast("Ya se está abriendo un libro, espera un momento…"); return; }
        File f = bookFile(b);
        if (!f.exists()) {
            toast("El archivo de este libro ya no está en la app. "
                    + "Si lo escaneaste, revisa que siga en su carpeta; si no, impórtalo de nuevo.");
            return;
        }
        openingBook = true;
        toast("Abriendo «" + b.title + "»…");
        new Thread(() -> {
            try {
                List<String> titles = new ArrayList<>(), texts = new ArrayList<>();
                List<String> imgs = new ArrayList<>();
                List<String> htmls = new ArrayList<>(), hrefs = new ArrayList<>();
                int total;
                switch (b.format) {
                    case "EPUB": {
                        ParsedEpub p = parseEpub(f, true);
                        titles = p.chapterTitles; texts = p.chapterTexts;
                        htmls = p.chapterHtmls; hrefs = p.chapterHrefs;
                        total = texts.size();
                        break;
                    }
                    case "CBZ":
                    case "CBR": imgs = comicImages(b, f); total = imgs.size(); break;
                    case "PDF": total = -1; break; // se abre en hilo principal
                    default: {
                        for (String[] ch : parseTxt(f)) { titles.add(ch[0]); texts.add(ch[1]); }
                        total = texts.size();
                    }
                }
                final List<String> titlesF = titles, textsF = texts, imgsF = imgs, htmlsF = htmls, hrefsF = hrefs;
                final int totalF = total;
                handler.post(() -> {
                    openingBook = false;
                    if (totalF == 0) {
                        toast("Este libro no tiene páginas ni capítulos legibles. "
                                + "Puede estar dañado o protegido (DRM); AZW3 y DjVu no están soportados.");
                        return;
                    }
                    current = b;
                    chapterTitles = titlesF; chapterTexts = textsF; cbzEntries = imgsF;
                    chapterHtmls = htmlsF; chapterHrefs = hrefsF;
                    if (b.format.equals("PDF")) {
                        try {
                            closePdf();
                            pdfFd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
                            pdf = new PdfRenderer(pdfFd);
                            b.totalUnits = pdf.getPageCount();
                            if (b.totalUnits <= 0) throw new Exception("PDF sin páginas");
                        } catch (Exception e) {
                            toast("No se pudo abrir el PDF: " + e.getMessage());
                            closePdf();
                            current = null;
                            return;
                        }
                    } else {
                        b.totalUnits = totalF;
                    }
                    unit = Math.max(0, Math.min(b.unit, Math.max(0, b.totalUnits - 1)));
                    b.lastRead = System.currentTimeMillis();
                    readerStart = System.currentTimeMillis();
                    lastBreakReminder = readerStart;
                    rtl = prefs.getBoolean("rtl_" + b.id, false);
                    saveData();
                    showReader();
                });
            } catch (Exception e) {
                handler.post(() -> {
                    openingBook = false;
                    toast("No se pudo abrir: " + (e.getMessage() == null ? "archivo no legible" : e.getMessage()));
                });
            }
        }).start();
    }

    private void closePdf() {
        synchronized (MainActivity.this) {
            try { if (pdf != null) pdf.close(); } catch (Exception ignored) { }
            try { if (pdfFd != null) pdfFd.close(); } catch (Exception ignored) { }
            pdf = null; pdfFd = null;
        }
    }

    private void exitReader() {
        saveReaderPosition();
        if (current != null && readerStart > 0) {
            long sessionMs = System.currentTimeMillis() - readerStart;
            current.readingMillis += sessionMs;
            String todayKey = "readMs_" + new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date());
            prefs.edit().putLong(todayKey, prefs.getLong(todayKey, 0) + sessionMs).apply();
            java.util.Set<String> days = new HashSet<>(prefs.getStringSet("readingDays", new HashSet<>()));
            days.add(new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date()));
            prefs.edit().putStringSet("readingDays", days).apply();
        }
        readerStart = 0;
        handler.removeCallbacks(readerStatusTick);
        readerStatusLabel = null;
        stopAutoScroll();
        stopTtsCenter();
        if (tts != null) tts.stop();
        closePdf();
        saveData();
        showLibrary();
    }

    // Guardado del lector con espera: pasar páginas rápido ya no escribe
    // los tres JSON ni refresca el widget en cada toque.
    private final Runnable pendingReaderSave = () -> { saveReaderPosition(); saveData(); };
    private void scheduleReaderSave() {
        handler.removeCallbacks(pendingReaderSave);
        handler.postDelayed(pendingReaderSave, 700);
    }

    private void saveReaderPosition() {
        if (current == null) return;
        current.unit = unit;
        if (isPageFormat(current)) {
            current.unitRatio = 0;
            current.progress = current.totalUnits > 0 ? (unit + 1.0) / current.totalUnits : 0;
        } else {
            double ratio = 0;
            if (readerScroll != null && readerText != null) {
                int max = readerText.getHeight() - readerScroll.getHeight();
                if (max > 0) ratio = Math.max(0, Math.min(1, (double) readerScroll.getScrollY() / max));
            }
            current.unitRatio = ratio;
            current.progress = current.totalUnits > 0 ? (unit + ratio) / current.totalUnits : 0;
        }
        if (current.progress >= 0.999) { current.progress = 1; current.finished = true; }
        current.lastRead = System.currentTimeMillis();
    }

    private void showReader() {
        Theme t = theme();
        applyWindow(t);
        applyBrightness();
        if (prefs.getBoolean("fullscreen", false)) enterFullscreen(); else exitFullscreen();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(readerBackground(t));
        if (isTv()) root.setPadding(dp(24), dp(16), dp(24), dp(16));
        barsVisible = !rBool("focusMode", false);

        // Barra superior
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(t.surface);
        top.setPadding(dp(8), dp(6), dp(8), dp(6));
        Button back = btn("←", t.surface, t.text);
        back.setContentDescription("Volver a la biblioteca");
        back.setOnClickListener(v -> exitReader());
        back.setMinWidth(dp(52)); back.setMinHeight(dp(52));
        top.addView(back, lpWrap());
        readerTitle = tv(current.title, 15, t.text, true);
        readerTitle.setMaxLines(2);
        readerTitle.setEllipsize(TextUtils.TruncateAt.END);
        readerTitle.setPadding(dp(8), 0, dp(8), 0);
        top.addView(readerTitle, lp(0, LinearLayout.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) readerTitle.getLayoutParams()).weight = 1;
        Button fav = btn(current.favorite ? "★" : "☆", t.surface, t.accent);
        fav.setContentDescription(current.favorite ? "Quitar de favoritos" : "Agregar a favoritos");
        fav.setOnClickListener(v -> {
            current.favorite = !current.favorite;
            fav.setText(current.favorite ? "★" : "☆");
            fav.setContentDescription(current.favorite ? "Quitar de favoritos" : "Agregar a favoritos");
            saveData();
        });
        fav.setMinWidth(dp(52)); fav.setMinHeight(dp(52));
        top.addView(fav, lpWrap());
        Button more = btn("⋮", t.surface, t.text);
        more.setContentDescription("Más opciones del lector");
        more.setOnClickListener(v -> readerMenu(v));
        more.setMinWidth(dp(52)); more.setMinHeight(dp(52));
        top.addView(more, lpWrap());
        readerTopBar = top;
        top.setVisibility(barsVisible ? View.VISIBLE : View.GONE);
        root.addView(top, lpMatch());

        // Contenido
        if (isPageFormat(current)) {
            pageImage = new TouchImageView(this);
            pageImage.setBackground(readerBackground(t));
            root.addView(pageImage, lp(LinearLayout.LayoutParams.MATCH_PARENT, 0));
            ((LinearLayout.LayoutParams) pageImage.getLayoutParams()).weight = 1;
            readerScroll = null; readerText = null;
        } else {
            readerScroll = new ScrollView(this);
            if (eink()) readerScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
            readerText = new TextView(this);
            int side = readerSidePaddingPx();
            readerText.setPadding(side, dp(18), side, dp(60));
            readerText.setTextIsSelectable(true);
            readerText.setCustomSelectionActionModeCallback(new ActionMode.Callback() {
                public boolean onCreateActionMode(ActionMode mode, Menu menu) {
                    menu.add(0, 901, 0, "📖 Diccionario");
                    menu.add(0, 902, 1, "🖍 Subrayar");
                    return true;
                }
                public boolean onPrepareActionMode(ActionMode mode, Menu menu) { return false; }
                public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
                    if (item.getItemId() == 901) { dictionarySelection(); mode.finish(); return true; }
                    if (item.getItemId() == 902) { addHighlight(); mode.finish(); return true; }
                    return false;
                }
                public void onDestroyActionMode(ActionMode mode) { }
            });
            readerScroll.addView(readerText);
            root.addView(readerScroll, lp(LinearLayout.LayoutParams.MATCH_PARENT, 0));
            ((LinearLayout.LayoutParams) readerScroll.getLayoutParams()).weight = 1;
            pageImage = null;
        }

        attachTapZones(isPageFormat(current) ? pageImage : readerScroll);

        // Barra inferior
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setBackgroundColor(t.surface);
        bottom.setPadding(dp(10), dp(6), dp(10), dp(10));

        LinearLayout progRow = new LinearLayout(this);
        progRow.setOrientation(LinearLayout.HORIZONTAL);
        progRow.setGravity(Gravity.CENTER_VERTICAL);
        Button prev = btn("◀", t.surface, t.text);
        prev.setContentDescription(isPageFormat(current) ? "Página anterior" : "Pantalla o capítulo anterior");
        prev.setOnClickListener(v -> stepUnit(rtl && isPageFormat(current) ? 1 : -1));
        prev.setMinWidth(dp(52)); prev.setMinHeight(dp(52));
        progRow.addView(prev, lpWrap());
        progressSeek = seek();
        progressSeek.setContentDescription(isPageFormat(current)
                ? "Ir a una página" : "Ir a un capítulo");
        progressSeek.setMax(Math.max(1, current.totalUnits - 1));
        progressSeek.setProgress(unit);
        progressSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                if (fromUser) updateProgressLabel(p);
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { goToUnit(s.getProgress(), 0); }
        });
        progRow.addView(progressSeek, lp(0, LinearLayout.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) progressSeek.getLayoutParams()).weight = 1;
        Button next = btn("▶", t.surface, t.text);
        next.setContentDescription(isPageFormat(current) ? "Página siguiente" : "Pantalla o capítulo siguiente");
        next.setOnClickListener(v -> stepUnit(rtl && isPageFormat(current) ? -1 : 1));
        next.setMinWidth(dp(52)); next.setMinHeight(dp(52));
        progRow.addView(next, lpWrap());
        bottom.addView(progRow, lpMatch());

        progressLabel = tv("", 13, t.muted, false);
        progressLabel.setGravity(Gravity.CENTER);
        progressLabel.setMaxLines(2); progressLabel.setEllipsize(TextUtils.TruncateAt.END);
        bottom.addView(progressLabel, lpMatch());
        readerStatusLabel = tv("", 12, t.muted, false);
        readerStatusLabel.setGravity(Gravity.CENTER);
        readerStatusLabel.setMaxLines(2); readerStatusLabel.setEllipsize(TextUtils.TruncateAt.END);
        bottom.addView(readerStatusLabel, lpMatch());

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setGravity(Gravity.CENTER);
        readerBottomBar = bottom;
        bottom.setVisibility(barsVisible ? View.VISIBLE : View.GONE);
        String[][] toolDefs = isPageFormat(current)
                ? new String[][]{{"🔖", "bm"}, {"Aa", "aa"}, {"⛶", "fs"}, {"⇄", "rtl"}}
                : new String[][]{{"☰", "toc"}, {"🔖", "bm"}, {"🖍", "hl"}, {"🔊", "tts"}, {"🔍", "search"}, {"Aa", "aa"}};
        java.util.Map<String, String> toolLabels = new java.util.HashMap<>();
        toolLabels.put("toc", "Índice de capítulos");
        toolLabels.put("bm", "Marcadores");
        toolLabels.put("hl", "Subrayar selección");
        toolLabels.put("tts", "Leer en voz alta");
        toolLabels.put("search", "Buscar en el libro");
        toolLabels.put("aa", "Ajustes de lectura: letra, tema y perfiles");
        toolLabels.put("fs", "Pantalla completa");
        toolLabels.put("rtl", "Sentido de lectura manga");
        for (String[] def : toolDefs) {
            Button tb = btn(def[0], t.surface, t.text);
            tb.setTextSize(17);
            tb.setMinHeight(dp(52));
            tb.setContentDescription(toolLabels.get(def[1]));
            final String action = def[1];
            tb.setOnClickListener(v -> readerTool(action));
            LinearLayout.LayoutParams tp = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT);
            tp.weight = 1;
            tools.addView(tb, tp);
        }
        bottom.addView(tools, lpMatch());
        root.addView(bottom, lpMatch());

        applySystemInsets(root);
        int warm = rInt("warmFilter", 0);
        boolean rulerOn = rBool("readingRuler", false) && !isPageFormat(current);
        if ((warm > 0 && !eink()) || rulerOn) {
            FrameLayout wrap = new FrameLayout(this);
            wrap.addView(root, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            View overlay = new View(this);
            overlay.setBackgroundColor(Color.argb(Math.min(110, warm * 3), 255, 140, 0));
            overlay.setClickable(false);
            if (warm > 0 && !eink()) wrap.addView(overlay, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            if (rulerOn) {
                View band = new View(this);
                band.setBackgroundColor(Color.argb(46, Color.red(t.accent), Color.green(t.accent), Color.blue(t.accent)));
                band.setClickable(false);
                FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, dp(54));
                blp.gravity = Gravity.CENTER_VERTICAL;
                wrap.addView(band, blp);
            }
            setContentView(wrap);
        } else {
            setContentView(root);
        }
        renderUnit(current.unitRatio);
        handler.removeCallbacks(readerStatusTick);
        handler.post(readerStatusTick);
    }

    // Barra de estado del lector: reloj, batería, sesión y tiempo restante.
    private final Runnable readerStatusTick = new Runnable() {
        @Override public void run() {
            if (current == null || readerStatusLabel == null) return;
            java.util.List<String> parts = new ArrayList<>();
            if (prefs.getBoolean("showClock", true))
                parts.add(new SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date()));
            if (prefs.getBoolean("showBattery", true)) {
                Intent bi = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (bi != null) {
                    int level = bi.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                    int scale = bi.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                    if (level >= 0 && scale > 0) parts.add("🔋 " + Math.round(level * 100f / scale) + "%");
                }
            }
            long sessionMin = readerStart > 0 ? (System.currentTimeMillis() - readerStart) / 60000 : 0;
            if (prefs.getBoolean("showSession", true)) parts.add("Sesión " + sessionMin + " min");
            if (prefs.getBoolean("showRemaining", true)) {
                String rem = estimatedRemaining();
                if (!rem.isEmpty()) parts.add(rem);
            }
            readerStatusLabel.setText(joinParts(parts, "  ·  "));
            readerStatusLabel.setVisibility(parts.isEmpty() ? View.GONE : View.VISIBLE);
            int breakMin = prefs.getInt("breakReminderMin", 0);
            if (breakMin > 0 && readerStart > 0) {
                long now = System.currentTimeMillis();
                if (lastBreakReminder == 0) lastBreakReminder = readerStart;
                if (now - lastBreakReminder >= breakMin * 60000L) {
                    lastBreakReminder = now;
                    toast("👀 Descanso visual: mira lejos 20 segundos");
                }
            }
            handler.postDelayed(this, 30000);
        }
    };
    private String estimatedRemaining() {
        if (current == null) return "";
        if (!isPageFormat(current) && !chapterTexts.isEmpty()) {
            long totalChars = 0, doneChars = 0;
            for (int i = 0; i < chapterTexts.size(); i++) {
                int len = chapterTexts.get(i).length();
                totalChars += len;
                if (i < unit) doneChars += len;
                else if (i == unit) doneChars += (long) (len * current.unitRatio);
            }
            long remainWords = Math.max(0, (totalChars - doneChars) / 5);
            int wpm = Math.max(60, prefs.getInt("wordsPerMinute", 200));
            long mins = remainWords / wpm;
            if (mins <= 0) return "Casi terminas";
            return mins < 60 ? "Quedan ~" + mins + " min" : "Quedan ~" + (mins / 60) + " h " + (mins % 60) + " min";
        }
        if (current.progress > 0.02 && current.readingMillis > 60000) {
            long remain = (long) (current.readingMillis / current.progress) - current.readingMillis;
            long mins = Math.max(0, remain / 60000);
            return mins < 60 ? "Quedan ~" + mins + " min" : "Quedan ~" + (mins / 60) + " h " + (mins % 60) + " min";
        }
        return "";
    }

    private void toggleBars() {
        barsVisible = !barsVisible;
        if (readerTopBar != null) readerTopBar.setVisibility(barsVisible ? View.VISIBLE : View.GONE);
        if (readerBottomBar != null) readerBottomBar.setVisibility(barsVisible ? View.VISIBLE : View.GONE);
    }
    private void attachTapZones(View v) {
        if (v == null) return;
        final float[] down = new float[2];
        final long[] downAt = new long[1];
        v.setOnTouchListener((view, e) -> {
            if (!prefs.getBoolean("tapZones", true)) return false;
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                down[0] = e.getX(); down[1] = e.getY(); downAt[0] = System.currentTimeMillis();
                return false;
            }
            if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                long dt = System.currentTimeMillis() - downAt[0];
                float dx = Math.abs(e.getX() - down[0]), dy = Math.abs(e.getY() - down[1]);
                if (dt < 280 && dx < dp(18) && dy < dp(18)
                        && (readerText == null || readerText.getSelectionStart() < 0
                            || readerText.getSelectionStart() == readerText.getSelectionEnd())) {
                    float x = e.getX();
                    int w = view.getWidth();
                    int zone = x < w * 0.25f ? 0 : x > w * 0.75f ? 2 : 1;
                    String[] keys = {"tapLeft", "tapCenter", "tapRight"};
                    int[] defs = {0, 2, 1}; // anterior, barras, siguiente
                    runTapAction(prefs.getInt(keys[zone], defs[zone]));
                    return true;
                }
            }
            return false;
        });
    }

    private static final String[] TAP_ACTIONS = {
        "Página anterior", "Página siguiente", "Mostrar/ocultar barras", "Marcador rápido",
        "Leer en voz alta", "Desplazamiento automático", "Índice de capítulos", "Nada"
    };
    private void runTapAction(int action) {
        switch (action) {
            case 0: stepUnit(rtl && isPageFormat(current) ? 1 : -1); break;
            case 1: stepUnit(rtl && isPageFormat(current) ? -1 : 1); break;
            case 2: toggleBars(); break;
            case 3: addBookmark(); break;
            case 4: if (!isPageFormat(current)) ttsDialog(); break;
            case 5: if (!isPageFormat(current)) toggleAutoScroll(); break;
            case 6: if (!isPageFormat(current)) showChapters(); break;
            default: break;
        }
    }

    private void readerTool(String action) {
        switch (action) {
            case "toc": showChapters(); break;
            case "bm": showBookmarks(); break;
            case "tts": ttsDialog(); break;
            case "search": searchInBook(); break;
            case "hl": addHighlight(); break;
            case "aa": readerSettings(); break;
            case "fs": toggleFullscreen(); break;
            case "rtl":
                rtl = !rtl;
                prefs.edit().putBoolean("rtl_" + current.id, rtl).apply();
                toast(rtl ? "Lectura derecha → izquierda (manga): ▶ retrocede" : "Lectura izquierda → derecha");
                break;
        }
    }

    private void toggleFullscreen() {
        boolean fs = !prefs.getBoolean("fullscreen", false);
        prefs.edit().putBoolean("fullscreen", fs).apply();
        if (fs) enterFullscreen(); else exitFullscreen();
        toast(fs ? "Pantalla completa activada" : "Pantalla completa desactivada");
    }

    private void enterFullscreen() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }
    private void exitFullscreen() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
    }

    private void updateProgressLabel(int u) {
        if (progressLabel == null || current == null) return;
        String what = isPageFormat(current)
                ? "Página " + (u + 1) + " de " + current.totalUnits
                : "Capítulo " + (u + 1) + " de " + current.totalUnits
                        + (u < chapterTitles.size() ? " · " + chapterTitles.get(u) : "");
        double pct = current.totalUnits > 0 ? (u + 1.0) / current.totalUnits * 100 : 0;
        progressLabel.setText(what + "  ·  " + Math.round(pct) + "%");
    }

    private void stepUnit(int delta) {
        if (current == null) return;
        if (!isPageFormat(current) && delta != 0 && readerScroll != null) {
            // Primero avanza por pantallas dentro del capítulo, como pasar página.
            int max = readerText.getHeight() - readerScroll.getHeight();
            int y = readerScroll.getScrollY();
            int step = (int) (readerScroll.getHeight() * 0.88);
            if (delta > 0 && y < max - dp(10)) {
                if (eink()) readerScroll.scrollTo(0, Math.min(max, y + step)); else readerScroll.smoothScrollTo(0, Math.min(max, y + step));
                scheduleReaderSave();
                return;
            }
            if (delta < 0 && y > dp(10)) {
                if (eink()) readerScroll.scrollTo(0, Math.max(0, y - step)); else readerScroll.smoothScrollTo(0, Math.max(0, y - step));
                scheduleReaderSave();
                return;
            }
        }
        goToUnit(unit + delta, delta < 0 ? 1 : 0);
    }

    private void goToUnit(int target, double ratio) {
        if (current == null || current.totalUnits <= 0) return;
        int clamped = Math.max(0, Math.min(target, current.totalUnits - 1));
        if (clamped == unit && target != unit) {
            toast(target < 0 ? "Ya estás al inicio" : "Ya estás al final 🎉");
            if (target >= current.totalUnits) {
                current.finished = true; current.progress = 1; saveData();
            }
            return;
        }
        lastDirection = clamped >= unit ? 1 : -1;
        unit = clamped;
        renderUnit(ratio);
        animatePageTurn();
    }
    private void animatePageTurn() {
        int anim = prefs.getInt("pageAnim", 1); // 0 ninguna, 1 deslizar, 2 fundido, 3 zoom suave
        View content = isPageFormat(current) ? pageImage : readerScroll;
        if (content == null || anim == 0 || eink()) return;
        content.animate().cancel();
        if (anim == 1) {
            content.setTranslationX(lastDirection * dp(46));
            content.setAlpha(0.35f);
            content.animate().translationX(0).alpha(1f).setDuration(190).start();
        } else if (anim == 2) {
            content.setAlpha(0.15f);
            content.animate().alpha(1f).setDuration(220).start();
        } else {
            content.setScaleX(0.965f); content.setScaleY(0.965f); content.setAlpha(0.5f);
            content.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(210).start();
        }
    }

    private CharSequence maybeBionic(CharSequence text) {
        if (!rBool("bionic", false) || text == null || text.length() == 0) return text;
        SpannableStringBuilder sb = new SpannableStringBuilder(text);
        String plain = text.toString();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[\\p{L}\\p{N}]+").matcher(plain);
        int count = 0;
        while (m.find() && count++ < 20000) {
            int len = m.end() - m.start();
            int boldLen = Math.max(1, (int) Math.ceil(len * 0.45));
            sb.setSpan(new StyleSpan(Typeface.BOLD), m.start(), m.start() + boldLen,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return sb;
    }
    private void renderUnit(double ratio) {
        ttsBaseText = null;
        Theme t = theme();
        if (progressSeek != null) progressSeek.setProgress(unit);
        updateProgressLabel(unit);
        if (isPageFormat(current)) {
            renderPage();
        } else {
            if (unit >= chapterTexts.size()) return;
            float fontSize = rInt("fontSize", 18);
            float line = rInt("lineSpacing", 145) / 100f;
            readerText.setTextSize(fontSize);
            readerText.setLineSpacing(0, line);
            int opacity = Math.max(55, Math.min(100, rInt("textOpacity", 100)));
            readerText.setTextColor(Color.argb(opacity * 255 / 100,
                    Color.red(t.text), Color.green(t.text), Color.blue(t.text)));
            readerText.setBackgroundColor(Color.TRANSPARENT);
            readerText.setHighlightColor(Color.argb(90, Color.red(t.accent), Color.green(t.accent), Color.blue(t.accent)));
            readerText.setLetterSpacing(rInt("letterSpacing", 0) / 100f);
            Typeface base = readerTypeface();
            readerText.setTypeface(rBool("boldText", false)
                    ? Typeface.create(base, Typeface.BOLD) : base);
            applyAlignment(readerText);
            String title = unit < chapterTitles.size() ? chapterTitles.get(unit) : "";
            if (current.format.equals("EPUB") && unit < chapterHtmls.size()
                    && !chapterHtmls.get(unit).isEmpty()) {
                // Render completo: centrado, encabezados e imágenes a tamaño correcto.
                // Caché de un capítulo: rotar o tocar Aa no vuelve a parsear
                // el HTML ni a decodificar las imágenes del capítulo.
                String key = current.id + "|" + unit + "|" + screenWidthDp()
                        + "|" + rInt("margin", 22) + "|" + chapterHtmls.get(unit).length();
                if (!key.equals(richCacheKey) || richCache == null) {
                    richCache = epubRichText(chapterHtmls.get(unit),
                            unit < chapterHrefs.size() ? chapterHrefs.get(unit) : "");
                    richCacheKey = key;
                }
                readerText.setText(maybeBionic(richCache));
            } else {
                String body = chapterTexts.get(unit);
                int para = Math.max(0, Math.min(3, rInt("paraSpacing", 0)));
                if (para > 0) {
                    StringBuilder extra = new StringBuilder("\n\n");
                    for (int i = 0; i < para; i++) extra.append("\n");
                    body = body.replace("\n\n", extra.toString());
                }
                readerText.setText(maybeBionic((title.isEmpty() ? "" : title + "\n\n") + body));
            }
            readerScroll.post(() -> {
                int max = readerText.getHeight() - readerScroll.getHeight();
                readerScroll.scrollTo(0, max > 0 ? (int) (max * ratio) : 0);
            });
        }
        scheduleReaderSave();
    }

    private void renderPage() {
        final Book b = current;
        final int page = unit;
        if (b == null || page < 0) return;
        if ((b.format.equals("CBZ") || b.format.equals("CBR")) && page >= cbzEntries.size()) return;
        // Ancho según pantalla: teléfono no renderiza de más, tablet/TV
        // no se queda con una página borrosa estirada.
        final int targetW = Math.max(900, Math.min(1700,
                getResources().getDisplayMetrics().widthPixels));
        final boolean dbl = rBool("doublePage", false);
        final boolean crop = rBool("pageCrop", false);
        final boolean invert = rBool("pageInvert", false);
        final boolean gray = eink();
        final String key = b.id + "|" + page + "|" + targetW + "|" + dbl
                + "|" + crop + "|" + invert + "|" + gray + "|" + rtl;
        Bitmap cached = pageCache.get(key);
        if (cached != null) {
            if (pageImage != null) pageImage.setBitmap(cached);
            return;
        }
        // Un hilo y descarte de páginas viejas: pasar rápido no acumula
        // renders que ya nadie va a ver (batería y memoria).
        pageExecutor.execute(() -> {
            if (current != b || unit != page) return;
            Bitmap bmp = null;
            try {
                if (b.format.equals("CBZ") || b.format.equals("CBR")) {
                    byte[] bytes = readComicEntry(b, bookFile(b), cbzEntries.get(page), 24 * 1024 * 1024);
                    if (bytes != null) {
                        BitmapFactory.Options o = new BitmapFactory.Options();
                        o.inJustDecodeBounds = true;
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
                        int sample = 1;
                        // Techo también de alto (como PDF): página de cómic
                        // altísima no agota la memoria al decodificar.
                        while (o.outWidth / (sample * 2) >= targetW
                                || o.outHeight / (sample * 2) >= targetW * 3) sample *= 2;
                        o.inJustDecodeBounds = false; o.inSampleSize = sample;
                        if (gray || lowRam()) o.inPreferredConfig = Bitmap.Config.RGB_565;
                        bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
                        if (dbl && page + 1 < cbzEntries.size() && bmp != null) {
                            byte[] b2 = readComicEntry(b, bookFile(b), cbzEntries.get(page + 1), 24 * 1024 * 1024);
                            // La segunda página muestrea con SUS medidas: reusar
                            // las opciones de la primera podía decodificarla
                            // gigante si era mucho mayor que ella.
                            Bitmap second = null;
                            if (b2 != null) {
                                BitmapFactory.Options o2 = new BitmapFactory.Options();
                                o2.inJustDecodeBounds = true;
                                BitmapFactory.decodeByteArray(b2, 0, b2.length, o2);
                                int s2 = 1;
                                while (o2.outWidth / (s2 * 2) >= targetW
                                        || o2.outHeight / (s2 * 2) >= targetW * 3) s2 *= 2;
                                o2.inJustDecodeBounds = false; o2.inSampleSize = s2;
                                if (gray || lowRam()) o2.inPreferredConfig = Bitmap.Config.RGB_565;
                                second = BitmapFactory.decodeByteArray(b2, 0, b2.length, o2);
                            }
                            if (second != null) {
                                int h = Math.max(bmp.getHeight(), second.getHeight());
                                Bitmap both = Bitmap.createBitmap(bmp.getWidth() + second.getWidth(), h, Bitmap.Config.ARGB_8888);
                                android.graphics.Canvas cv = new android.graphics.Canvas(both);
                                cv.drawColor(Color.WHITE);
                                // Manga RTL: la página siguiente va a la izquierda.
                                cv.drawBitmap(rtl ? second : bmp, 0, 0, null);
                                cv.drawBitmap(rtl ? bmp : second, (rtl ? second : bmp).getWidth(), 0, null);
                                bmp = both;
                            }
                        }
                    }
                } else if (pdf != null) {
                    synchronized (MainActivity.this) {
                        PdfRenderer.Page pg = pdf.openPage(page);
                        int w = targetW;
                        int h = Math.max(1, w * pg.getHeight() / Math.max(1, pg.getWidth()));
                        // Techo de memoria por página en PDFs muy altos.
                        if ((long) w * h > 6_000_000L) {
                            float f = (float) Math.sqrt(6_000_000.0 / ((double) w * h));
                            w = Math.max(320, (int) (w * f));
                            h = Math.max(320, (int) (h * f));
                        }
                        bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                        bmp.eraseColor(Color.WHITE);
                        pg.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                        pg.close();
                    }
                }
            } catch (Exception ignored) { }
            if (bmp != null && crop) {
                int cx = (int) (bmp.getWidth() * 0.04), cy = (int) (bmp.getHeight() * 0.04);
                if (bmp.getWidth() - cx * 2 > 50 && bmp.getHeight() - cy * 2 > 50)
                    bmp = Bitmap.createBitmap(bmp, cx, cy, bmp.getWidth() - cx * 2, bmp.getHeight() - cy * 2);
            }
            if (bmp != null && (invert || gray)) {
                Bitmap outBmp = Bitmap.createBitmap(bmp.getWidth(), bmp.getHeight(), Bitmap.Config.ARGB_8888);
                android.graphics.Canvas cv = new android.graphics.Canvas(outBmp);
                Paint paint = new Paint();
                ColorMatrix cm = new ColorMatrix();
                if (invert && !gray) {
                    cm.set(new float[]{-1,0,0,0,255, 0,-1,0,0,255, 0,0,-1,0,255, 0,0,0,1,0});
                } else {
                    cm.setSaturation(0);
                }
                paint.setColorFilter(new ColorMatrixColorFilter(cm));
                cv.drawBitmap(bmp, 0, 0, paint);
                bmp = outBmp;
            }
            if (bmp != null) pageCache.put(key, bmp);
            final Bitmap bmpF = bmp;
            handler.post(() -> {
                if (current == b && unit == page && pageImage != null) {
                    if (bmpF != null) pageImage.setBitmap(bmpF);
                    else toast("No se pudo mostrar esta página");
                }
            });
        });
    }

    private void readerMenu(View anchor) {
        PopupMenu pm = new PopupMenu(new ContextThemeWrapper(this, dialogThemeRes()), anchor);
        if (!isPageFormat(current)) {
            pm.getMenu().add("☰ Capítulos");
            pm.getMenu().add("🔊 Leer en voz alta");
            pm.getMenu().add("🔍 Buscar en el libro");
            pm.getMenu().add(autoScrolling ? "⏸ Detener desplazamiento automático" : "⏩ Desplazamiento automático");
            pm.getMenu().add("↗ Compartir fragmento");
        }
        if (current.format.equals("PDF")) pm.getMenu().add("📄 Texto del PDF (buscar / copiar)");
        pm.getMenu().add("🔖 Marcadores");
        if (!isPageFormat(current)) {
            pm.getMenu().add("🖍 Subrayar selección");
            pm.getMenu().add("📖 Diccionario / traducir selección");
            pm.getMenu().add("🖍 Ver subrayados de este libro");
        }
        pm.getMenu().add("🎨 Tema: " + theme().name);
        pm.getMenu().add("🎛 Perfil de lectura");
        pm.getMenu().add("📝 Mi vocabulario");
        pm.getMenu().add("🧠 Herramientas de estudio");
        pm.getMenu().add("⛶ Pantalla completa");
        pm.getMenu().add(current.finished ? "Marcar como no terminado" : "✓ Marcar terminado");
        pm.getMenu().add("ℹ Información del libro");
        pm.setOnMenuItemClickListener(item -> {
            String s = item.getTitle().toString();
            if (s.startsWith("☰")) showChapters();
            else if (s.startsWith("🔊")) ttsDialog();
            else if (s.startsWith("🔍")) searchInBook();
            else if (s.contains("desplazamiento")) toggleAutoScroll();
            else if (s.startsWith("↗")) shareExcerpt();
            else if (s.startsWith("📄")) pdfTextDialog();
            else if (s.startsWith("🔖")) showBookmarks();
            else if (s.contains("Subrayar")) addHighlight();
            else if (s.contains("Diccionario")) dictionarySelection();
            else if (s.contains("Ver subrayados")) bookHighlights();
            else if (s.startsWith("🎨")) pickTheme(() -> { saveReaderPosition(); showReader(); });
            else if (s.startsWith("🎛")) pickReadingProfile(true);
            else if (s.startsWith("📝")) showVocabulary();
            else if (s.startsWith("🧠")) studyToolsDialog();
            else if (s.startsWith("⛶")) toggleFullscreen();
            else if (s.contains("terminado")) {
                current.finished = !current.finished;
                if (current.finished) current.progress = 1;
                saveData(); toast(current.finished ? "✓ Marcado terminado" : "Marcado como no terminado");
            }
            else if (s.startsWith("ℹ")) bookInfo(current);
            return true;
        });
        pm.show();
    }

    private void pdfTextDialog() {
        toast("Extrayendo texto del PDF…");
        new Thread(() -> {
            String text = "";
            try {
                File f = bookFile(current);
                byte[] bytes;
                try (InputStream in = new FileInputStream(f)) {
                    bytes = readCapped(in, 64 * 1024 * 1024);
                }
                if (bytes == null) {
                    handler.post(() -> toast("Este PDF pesa más de 64 MB: se lee por páginas, "
                            + "pero no se extrae su texto completo de una vez."));
                    return;
                }
                text = PdfText.extract(bytes, 400000);
            } catch (Exception ignored) { }
            final String ft = text;
            handler.post(() -> {
                if (ft.trim().length() < 40) {
                    toast("Este PDF no trae texto extraíble (escaneado o fuente propia). Sin OCR no se puede leer como texto.");
                    return;
                }
                EditText q = input(); q.setHint("Buscar en el texto del PDF…");
                TextView tvw = tv(ft, 15, theme().text, false);
                tvw.setTextIsSelectable(true); tvw.setPadding(dp(18), dp(10), dp(18), dp(18));
                ScrollView sv = new ScrollView(this); sv.addView(tvw);
                LinearLayout box = new LinearLayout(this);
                box.setOrientation(LinearLayout.VERTICAL);
                box.addView(q, lpMatch()); box.addView(sv,
                        lp(LinearLayout.LayoutParams.MATCH_PARENT, dp(420)));
                q.addTextChangedListener(new TextWatcher() {
                    public void beforeTextChanged(CharSequence a, int b, int c, int d) { }
                    public void onTextChanged(CharSequence a, int b, int c, int d) { }
                    public void afterTextChanged(Editable e) {
                        String needle = e.toString().trim();
                        if (needle.isEmpty()) { tvw.setText(ft); return; }
                        SpannableStringBuilder sb = new SpannableStringBuilder(ft);
                        String low = ft.toLowerCase(Locale.ROOT), nlow = needle.toLowerCase(Locale.ROOT);
                        int idx = 0, hits = 0;
                        while ((idx = low.indexOf(nlow, idx)) >= 0 && hits < 500) {
                            sb.setSpan(new BackgroundColorSpan(Color.argb(120, 255, 213, 79)),
                                    idx, idx + needle.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                            idx += needle.length(); hits++;
                        }
                        tvw.setText(sb);
                        if (hits > 0) toast(hits + " coincidencia(s)");
                    }
                });
                dlg()
                        .setTitle("📄 Texto del PDF (" + ft.length() + " caracteres)")
                        .setView(box).setNegativeButton("Cerrar", null).show();
            });
        }).start();
    }
    private void showChapters() {
        String[] items = new String[chapterTitles.size()];
        for (int i = 0; i < items.length; i++)
            items[i] = (i == unit ? "▶ " : "") + (i + 1) + ". " + chapterTitles.get(i);
        dlg().setTitle("Capítulos")
                .setItems(items, (d, i) -> goToUnit(i, 0)).show();
    }

    // Marcadores
    private void showBookmarks() {
        List<Bookmark> mine = new ArrayList<>();
        for (Bookmark m : bookmarks) if (m.bookId.equals(current.id)) mine.add(m);
        mine.sort((a, b) -> a.unit != b.unit ? a.unit - b.unit : Double.compare(a.ratio, b.ratio));
        String[] items = new String[mine.size() + 1];
        items[0] = "＋ Agregar marcador aquí";
        for (int i = 0; i < mine.size(); i++) {
            Bookmark m = mine.get(i);
            items[i + 1] = "🔖 " + m.label + (m.note.isEmpty() ? "" : " — " + m.note);
        }
        dlg().setTitle("Marcadores")
                .setItems(items, (d, i) -> {
                    if (i == 0) addBookmark();
                    else bookmarkOptions(mine.get(i - 1));
                }).show();
    }

    private void addBookmark() {
        saveReaderPosition();
        EditText note = input();
        note.setHint("Nota (opcional)");
        String label = isPageFormat(current)
                ? "Página " + (unit + 1)
                : "Cap. " + (unit + 1) + (unit < chapterTitles.size() ? " · " + chapterTitles.get(unit) : "")
                        + " (" + Math.round(current.unitRatio * 100) + "%)";
        dlg().setTitle("🔖 " + label).setView(note)
                .setPositiveButton("Guardar", (d, i) -> {
                    Bookmark m = new Bookmark();
                    m.bookId = current.id; m.unit = unit; m.ratio = current.unitRatio;
                    m.label = label; m.note = note.getText().toString().trim();
                    bookmarks.add(m);
                    saveData();
                    toast("✓ Marcador guardado");
                })
                .setNegativeButton("Cancelar", null).show();
    }

    private void bookmarkOptions(Bookmark m) {
        dlg().setTitle("🔖 " + m.label)
                .setMessage(m.note.isEmpty() ? "Sin nota" : m.note)
                .setPositiveButton("Ir al marcador", (d, i) -> goToUnit(m.unit, m.ratio))
                .setNeutralButton("Eliminar", (d, i) -> {
                    bookmarks.remove(m); saveData(); toast("Marcador eliminado");
                })
                .setNegativeButton("Cerrar", null).show();
    }

    private void allBookmarks() {
        if (bookmarks.isEmpty()) { toast("Todavía no tienes marcadores"); return; }
        List<Bookmark> all = new ArrayList<>(bookmarks);
        all.sort((a, b) -> Long.compare(b.time, a.time));
        String[] items = new String[all.size()];
        for (int i = 0; i < all.size(); i++) {
            Bookmark m = all.get(i);
            String title = "Libro eliminado";
            for (Book b : books) if (b.id.equals(m.bookId)) title = b.title;
            items[i] = "🔖 " + title + " — " + m.label + (m.note.isEmpty() ? "" : " · " + m.note);
        }
        dlg().setTitle("Todos los marcadores")
                .setItems(items, (d, i) -> {
                    Bookmark m = all.get(i);
                    for (Book b : books) {
                        if (b.id.equals(m.bookId)) {
                            b.unit = m.unit; b.unitRatio = m.ratio;
                            openBook(b);
                            return;
                        }
                    }
                    toast("Ese libro ya no está en la biblioteca");
                }).show();
    }

    // Búsqueda en el libro
    private void searchInBook() {
        EditText q = input();
        q.setHint("Palabra o frase…");
        dlg().setTitle("🔍 Buscar en el libro").setView(q)
                .setPositiveButton("Buscar", (d, i) -> {
                    String needle = q.getText().toString().trim().toLowerCase(Locale.ROOT);
                    if (needle.isEmpty()) return;
                    List<String> labels = new ArrayList<>();
                    List<int[]> hits = new ArrayList<>(); // capítulo, posición
                    for (int c = 0; c < chapterTexts.size() && hits.size() < 60; c++) {
                        String text = chapterTexts.get(c);
                        String low = text.toLowerCase(Locale.ROOT);
                        int pos = 0;
                        while (hits.size() < 60) {
                            int found = low.indexOf(needle, pos);
                            if (found < 0) break;
                            int from = Math.max(0, found - 40);
                            int to = Math.min(text.length(), found + needle.length() + 40);
                            String snippet = text.substring(from, to).replace("\n", " ");
                            labels.add("Cap. " + (c + 1) + ": …" + snippet + "…");
                            hits.add(new int[]{c, found});
                            pos = found + needle.length();
                        }
                    }
                    if (hits.isEmpty()) { toast("Sin resultados para «" + needle + "»"); return; }
                    dlg()
                            .setTitle(hits.size() + " resultado(s)")
                            .setItems(labels.toArray(new String[0]), (d2, which) -> {
                                int[] hit = hits.get(which);
                                double ratio = chapterTexts.get(hit[0]).length() > 0
                                        ? (double) hit[1] / chapterTexts.get(hit[0]).length() : 0;
                                goToUnit(hit[0], Math.max(0, ratio - 0.02));
                            }).show();
                })
                .setNegativeButton("Cancelar", null).show();
    }

    private void shareExcerpt() {
        if (unit >= chapterTexts.size()) return;
        String text = chapterTexts.get(unit);
        String excerpt = text.substring(0, Math.min(600, text.length()));
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, current.title);
        i.putExtra(Intent.EXTRA_TEXT, "«" + excerpt + "…»\n— " + current.title
                + (current.author.isEmpty() ? "" : ", " + current.author));
        startActivity(Intent.createChooser(i, "Compartir fragmento"));
    }

    // Desplazamiento automático
    private final Runnable autoScrollStep = new Runnable() {
        public void run() {
            if (!autoScrolling || readerScroll == null) return;
            int max = readerText.getHeight() - readerScroll.getHeight();
            if (readerScroll.getScrollY() >= max - 2) {
                if (unit < current.totalUnits - 1) { goToUnit(unit + 1, 0); }
                else { stopAutoScroll(); toast("Fin del libro 🎉"); return; }
            } else if (eink()) {
                // E-Ink: pasos más grandes y menos refrescos por segundo.
                readerScroll.scrollBy(0, Math.max(1, prefs.getInt("autoSpeed", 2)) * 8);
            } else {
                // Suave: acumula fracción de píxel para no dar saltos.
                autoScrollAccum += Math.max(1, prefs.getInt("autoSpeed", 2)) * 0.55f;
                int step = (int) autoScrollAccum;
                if (step > 0) { autoScrollAccum -= step; readerScroll.scrollBy(0, step); }
            }
            handler.postDelayed(this, eink() ? 400 : 50);
        }
    };
    private void toggleAutoScroll() {
        if (autoScrolling) { stopAutoScroll(); toast("Desplazamiento automático detenido"); }
        else {
            autoScrolling = true;
            handler.post(autoScrollStep);
            toast("⏩ Desplazamiento automático (velocidad en Aa)");
        }
    }
    private void stopAutoScroll() {
        autoScrolling = false;
        handler.removeCallbacks(autoScrollStep);
    }

    private void copyGlobalToBook() {
        if (current == null) return;
        SharedPreferences.Editor e = prefs.edit();
        String[] ints = {"theme", "fontSize", "lineSpacing", "margin", "fontFamily", "textAlign",
                "letterSpacing", "textOpacity", "warmFilter", "brightness", "bgTexture"};
        for (String k : ints) if (prefs.contains(k)) e.putInt(bookKey(k), prefs.getInt(k, 0));
        String[] bools = {"boldText", "focusMode", "hyphenation", "pageInvert", "pageCrop", "doublePage"};
        for (String k : bools) if (prefs.contains(k)) e.putBoolean(bookKey(k), prefs.getBoolean(k, false));
        e.apply();
    }

    // Ajustes de lectura
    private void readerSettings() {
        Theme t = theme();
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(14), dp(22), dp(14));
        sv.addView(box);

        Button profileBtn = btn("🎛 Perfil de lectura (Novela, Estudio, Noche…)", t.accent, t.onAccent);
        profileBtn.setOnClickListener(v -> pickReadingProfile(true));
        box.addView(profileBtn, optionLp());
        CheckBox perBook = check();
        perBook.setMinHeight(dp(48));
        perBook.setText("📌 Ajustes solo para este libro (tema, letra, fondo, PDF/cómic)");
        perBook.setTextColor(t.text);
        perBook.setChecked(perBookOn());
        perBook.setOnCheckedChangeListener((v, checked) -> {
            prefs.edit().putBoolean("perBook_" + current.id, checked).apply();
            if (checked) copyGlobalToBook();
            toast(checked ? "📌 Este libro tendrá sus propios ajustes" : "Este libro usa los ajustes globales");
            saveReaderPosition();
            showReader();
            handler.postDelayed(this::readerSettings, 120);
        });
        box.addView(perBook, lpMatch());
        if (perBookOn()) {
            Button resetBook = btn("↺ Restablecer ajustes de este libro", t.surface, t.text);
            resetBook.setOnClickListener(v -> {
                SharedPreferences.Editor e = prefs.edit();
                for (String k : new ArrayList<>(prefs.getAll().keySet()))
                    if (k.startsWith("book_" + current.id + "_")) e.remove(k);
                e.apply();
                copyGlobalToBook();
                toast("Ajustes del libro restablecidos desde los globales");
                saveReaderPosition(); showReader();
            });
            box.addView(resetBook, optionLp());
        }

        box.addView(tv("Tema", 16, t.text, true));
        HorizontalScrollView thScroll = new HorizontalScrollView(this);
        LinearLayout thRow = new LinearLayout(this);
        thRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < THEMES.length; i++) {
            final int idx = i;
            Button tb = btn((i == rInt("theme", prefs.getInt("theme", 0)) ? "✓ " : "") + THEMES[i].name,
                    THEMES[i].bg, THEMES[i].text);
            tb.setOnClickListener(v -> {
                if (perBookOn()) putRInt("theme", idx);
                else prefs.edit().putInt("theme", idx).putBoolean("customTheme", false)
                        .putBoolean("einkMode", idx == THEME_EINK).apply();
                saveReaderPosition();
                showReader();
            });
            LinearLayout.LayoutParams tp = lpWrap(); tp.rightMargin = dp(8);
            thRow.addView(tb, tp);
        }
        thScroll.addView(thRow);
        box.addView(thScroll, lpMatch());

        addSettingSeek(box, t, "Tamaño de letra", 12, 34, rInt("fontSize", 18), "fontSize", " sp");
        addSettingSeek(box, t, "Interlineado", 100, 220, rInt("lineSpacing", 145), "lineSpacing", "%");
        addSettingSeek(box, t, "Márgenes", 6, 56, rInt("margin", 22), "margin", " dp");
        addSettingSeek(box, t, "Espaciado entre letras", -2, 12, rInt("letterSpacing", 0), "letterSpacing", "");
        addSettingSeek(box, t, "Espaciado entre párrafos (líneas extra)", 0, 3, rInt("paraSpacing", 0), "paraSpacing", "");
        addSettingSeek(box, t, "Intensidad del texto", 55, 100, rInt("textOpacity", 100), "textOpacity", "%");
        addSettingSeek(box, t, "Velocidad desplazamiento automático", 1, 8, prefs.getInt("autoSpeed", 2), "autoSpeed", "");

        String[] fams = {"Serif (libro clásico)", "Sans (moderna)", "Monoespaciada"};
        Button famBtn = btn("Fuente: " + fams[rInt("fontFamily", 0)], t.surface, t.text);
        famBtn.setOnClickListener(v -> {
            int next = (rInt("fontFamily", 0) + 1) % fams.length;
            putRInt("fontFamily", next);
            famBtn.setText("Fuente: " + fams[next]);
            applyTextSettings();
        });
        LinearLayout.LayoutParams fp = lpMatch(); fp.topMargin = dp(14);
        box.addView(famBtn, fp);
        CheckBox bold = check();
        bold.setMinHeight(dp(48));
        bold.setText("Texto en negrita");
        bold.setTextColor(t.text);
        bold.setChecked(rBool("boldText", false));
        bold.setOnCheckedChangeListener((v, checked) -> { putRBool("boldText", checked); applyTextSettings(); });
        box.addView(bold, lpMatch());
        CheckBox bionic = check(); bionic.setMinHeight(dp(48));
        bionic.setText("Lectura rápida (bionic: negrita al inicio de cada palabra)");
        bionic.setTextColor(t.text); bionic.setChecked(rBool("bionic", false));
        bionic.setOnCheckedChangeListener((v, checked) -> putRBool("bionic", checked));
        box.addView(bionic, lpMatch());
        CheckBox ruler = check(); ruler.setMinHeight(dp(48));
        ruler.setText("Regla de lectura (banda para enfocar la línea)");
        ruler.setTextColor(t.text); ruler.setChecked(rBool("readingRuler", false));
        ruler.setOnCheckedChangeListener((v, checked) -> putRBool("readingRuler", checked));
        box.addView(ruler, lpMatch());
        String[] bgNames = {"Liso", "Papel rayado", "Puntos", "Degradado", "Viñeta suave"};
        Button bgBtn = btn("🖼 Fondo del lector: " + bgNames[rInt("bgTexture", 0)], t.surface, t.text);
        bgBtn.setOnClickListener(v -> {
            int next = (rInt("bgTexture", 0) + 1) % bgNames.length;
            putRInt("bgTexture", next);
            bgBtn.setText("🖼 Fondo del lector: " + bgNames[next]);
        });
        box.addView(bgBtn, optionLp());
        Button accentBtn = btn("🎨 Color de acento: " + ACCENT_NAMES[prefs.getInt("accentPreset", 0)], t.surface, t.text);
        accentBtn.setOnClickListener(v -> {
            int next = (prefs.getInt("accentPreset", 0) + 1) % ACCENT_NAMES.length;
            prefs.edit().putInt("accentPreset", next).apply();
            accentBtn.setText("🎨 Color de acento: " + ACCENT_NAMES[next]);
        });
        box.addView(accentBtn, optionLp());

        CheckBox keep = check();

        keep.setMinHeight(dp(48));
        keep.setText("Mantener pantalla encendida al leer");
        keep.setTextColor(t.text);
        keep.setChecked(prefs.getBoolean("keepScreen", false));
        keep.setOnCheckedChangeListener((v, checked) -> {
            prefs.edit().putBoolean("keepScreen", checked).apply();
            applyWindow(theme());
        });
        box.addView(keep, lpMatch());

        CheckBox fs = check();

        fs.setMinHeight(dp(48));
        fs.setText("Pantalla completa en el lector");
        fs.setTextColor(t.text);
        fs.setChecked(prefs.getBoolean("fullscreen", false));
        fs.setOnCheckedChangeListener((v, checked) -> {
            prefs.edit().putBoolean("fullscreen", checked).apply();
            if (checked) enterFullscreen(); else exitFullscreen();
        });
        box.addView(fs, lpMatch());

        addSettingSeek(box, t, "Brillo propio (0 = del teléfono)", 0, 100, rInt("brightness", 0), "brightness", "%");
        addSettingSeek(box, t, "Meta diaria de lectura", 5, 180, prefs.getInt("dailyGoalMin", 20), "dailyGoalMin", " min");
        CheckBox vol = check();
        vol.setMinHeight(dp(48));
        vol.setText("Pasar página con botones de volumen");
        vol.setTextColor(t.text);
        vol.setChecked(prefs.getBoolean("volumeKeys", false));
        vol.setOnCheckedChangeListener((v, checked) -> prefs.edit().putBoolean("volumeKeys", checked).apply());
        box.addView(vol, lpMatch());
        CheckBox night = check();
        night.setMinHeight(dp(48));
        night.setText("Modo noche automático (19:00–07:00)");
        night.setTextColor(t.text);
        night.setChecked(prefs.getBoolean("autoNight", false));
        night.setOnCheckedChangeListener((v, checked) -> prefs.edit().putBoolean("autoNight", checked).apply());
        box.addView(night, lpMatch());
        String[] aligns = {"Izquierda", "Justificado", "Centro", "Derecha"};
        Button alignBtn = btn("Alineación: " + aligns[rInt("textAlign", 1)], t.surface, t.text);
        alignBtn.setOnClickListener(v -> {
            int next = (rInt("textAlign", 1) + 1) % aligns.length;
            putRInt("textAlign", next);
            alignBtn.setText("Alineación: " + aligns[next]);
            applyTextSettings();
        });
        box.addView(alignBtn, optionLp());
        Button fontBtn = btn(prefs.getBoolean("customFont", false)
                ? "🔤 Fuente importada activa (toca para quitar)" : "🔤 Importar fuente TTF/OTF", t.surface, t.text);
        fontBtn.setOnClickListener(v -> {
            if (prefs.getBoolean("customFont", false)) {
                prefs.edit().putBoolean("customFont", false).apply();
                fontBtn.setText("🔤 Importar fuente TTF/OTF");
                applyTextSettings();
            } else {
                Intent fi = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                fi.addCategory(Intent.CATEGORY_OPENABLE);
                fi.setType("*/*");
                startActivityForResult(fi, REQ_FONT);
            }
        });
        box.addView(fontBtn, optionLp());
        addSettingSeek(box, t, "Filtro cálido nocturno", 0, 40, rInt("warmFilter", 0), "warmFilter", "%");
        CheckBox tap = check();
        tap.setMinHeight(dp(48));
        tap.setText("Tocar lados para pasar página, centro para barras");
        tap.setTextColor(t.text);
        tap.setChecked(prefs.getBoolean("tapZones", true));
        tap.setOnCheckedChangeListener((v, checked) -> prefs.edit().putBoolean("tapZones", checked).apply());
        box.addView(tap, lpMatch());
        String[][] tapDefs = {{"⬅ Toque izquierdo", "tapLeft", "0"}, {"⏺ Toque centro", "tapCenter", "2"}, {"➡ Toque derecho", "tapRight", "1"}};
        for (String[] def : tapDefs) {
            final String key = def[1];
            final int defVal = Integer.parseInt(def[2]);
            Button tapBtn = btn(def[0] + ": " + TAP_ACTIONS[prefs.getInt(key, defVal)], t.surface, t.text);
            tapBtn.setOnClickListener(v -> {
                int next = (prefs.getInt(key, defVal) + 1) % TAP_ACTIONS.length;
                prefs.edit().putInt(key, next).apply();
                tapBtn.setText(def[0] + ": " + TAP_ACTIONS[next]);
            });
            box.addView(tapBtn, optionLp());
        }
        String[] animNames = {"Ninguna", "Deslizar", "Fundido", "Zoom suave"};
        Button animBtn = btn("🎞 Animación al pasar página: " + animNames[prefs.getInt("pageAnim", 1)], t.surface, t.text);
        animBtn.setOnClickListener(v -> {
            int next = (prefs.getInt("pageAnim", 1) + 1) % animNames.length;
            prefs.edit().putInt("pageAnim", next).apply();
            animBtn.setText("🎞 Animación al pasar página: " + animNames[next]);
        });
        box.addView(animBtn, optionLp());
        box.addView(tv("Barra de estado del lector", 16, t.text, true));
        addOptionCheck(box, t, "Mostrar reloj", "showClock", true);
        addOptionCheck(box, t, "Mostrar batería", "showBattery", true);
        addOptionCheck(box, t, "Mostrar tiempo de sesión", "showSession", true);
        addOptionCheck(box, t, "Mostrar tiempo restante estimado", "showRemaining", true);
        addSettingSeek(box, t, "Tu velocidad de lectura", 80, 450, prefs.getInt("wordsPerMinute", 200), "wordsPerMinute", " palabras/min");
        addSettingSeek(box, t, "Recordatorio de descanso visual (0 = no)", 0, 60, prefs.getInt("breakReminderMin", 0), "breakReminderMin", " min");
        CheckBox focus = check();
        focus.setMinHeight(dp(48));
        focus.setText("Modo enfoque (barras ocultas al abrir)");
        focus.setTextColor(t.text);
        focus.setChecked(rBool("focusMode", false));
        focus.setOnCheckedChangeListener((v, checked) -> putRBool("focusMode", checked));
        box.addView(focus, lpMatch());
        CheckBox hyph = check();
        hyph.setMinHeight(dp(48));
        hyph.setText("Separación de sílabas (guiones)");
        hyph.setTextColor(t.text);
        hyph.setChecked(rBool("hyphenation", true));
        hyph.setOnCheckedChangeListener((v, checked) -> {
            putRBool("hyphenation", checked); applyTextSettings();
        });
        box.addView(hyph, lpMatch());
        CheckBox invert = check();
        invert.setMinHeight(dp(48));
        invert.setText("PDF/cómic: invertir colores (noche)");
        invert.setTextColor(t.text);
        invert.setChecked(rBool("pageInvert", false));
        invert.setOnCheckedChangeListener((v, checked) -> putRBool("pageInvert", checked));
        box.addView(invert, lpMatch());
        CheckBox crop = check();
        crop.setMinHeight(dp(48));
        crop.setText("PDF/cómic: recortar márgenes");
        crop.setTextColor(t.text);
        crop.setChecked(rBool("pageCrop", false));
        crop.setOnCheckedChangeListener((v, checked) -> putRBool("pageCrop", checked));
        box.addView(crop, lpMatch());
        CheckBox dbl = check();
        dbl.setMinHeight(dp(48));
        dbl.setText("Manga/cómic: doble página en CBZ/CBR");
        dbl.setTextColor(t.text);
        dbl.setChecked(rBool("doublePage", false));
        dbl.setOnCheckedChangeListener((v, checked) -> putRBool("doublePage", checked));
        box.addView(dbl, lpMatch());
        addCredits(box, t);

        dlg().setTitle("Aa · Ajustes de lectura").setView(sv)
                .setPositiveButton("Listo", (d, i) -> {
                    saveReaderPosition();
                    showReader();
                }).show();
    }

    private void addSettingSeek(LinearLayout box, Theme t, String label, int min, int max,
                                int value, String prefKey, String suffix) {
        TextView lab = tv(label + ": " + value + suffix, 15, t.text, false);
        LinearLayout.LayoutParams lp1 = lpMatch(); lp1.topMargin = dp(16);
        box.addView(lab, lp1);
        SeekBar seek = seek();
        seek.setMax(max - min);
        seek.setProgress(Math.max(0, Math.min(max - min, value - min)));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                int v = min + p;
                lab.setText(label + ": " + v + suffix);
                if (prefKey.equals("autoSpeed") || prefKey.equals("dailyGoalMin")
                        || prefKey.equals("wordsPerMinute") || prefKey.equals("breakReminderMin"))
                    prefs.edit().putInt(prefKey, v).apply();
                else putRInt(prefKey, v);
                applyTextSettings();
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        box.addView(seek, lpMatch());
    }

    private void applyTextSettings() {
        if (readerText == null || current == null || isPageFormat(current)) return;
        Theme t = theme();
        readerText.setTextSize(rInt("fontSize", 18));
        readerText.setLineSpacing(0, rInt("lineSpacing", 145) / 100f);
        Typeface base = readerTypeface();
        readerText.setTypeface(rBool("boldText", false) ? Typeface.create(base, Typeface.BOLD) : base);
        readerText.setLetterSpacing(rInt("letterSpacing", 0) / 100f);
        applyAlignment(readerText);
        int side = readerSidePaddingPx();
        readerText.setPadding(side, dp(18), side, dp(60));
        int opacity = Math.max(55, Math.min(100, rInt("textOpacity", 100)));
        readerText.setTextColor(Color.argb(opacity * 255 / 100,
                Color.red(t.text), Color.green(t.text), Color.blue(t.text)));
        applyBrightness();
    }

    private void applyAlignment(TextView tv) {
        int align = rInt("textAlign", 1); // 0 izq, 1 justificado, 2 centro, 3 der
        if (Build.VERSION.SDK_INT >= 26) {
            tv.setJustificationMode(align == 1
                    ? Layout.JUSTIFICATION_MODE_INTER_WORD : Layout.JUSTIFICATION_MODE_NONE);
            tv.setHyphenationFrequency(rBool("hyphenation", true)
                    ? Layout.HYPHENATION_FREQUENCY_NORMAL : Layout.HYPHENATION_FREQUENCY_NONE);
        }
        tv.setGravity(align == 2 ? Gravity.CENTER_HORIZONTAL
                : align == 3 ? Gravity.END : Gravity.START);
    }

    // ---------- Voz (TTS) con centro MediaSession ----------
    private void ensureTts() {
        if (tts == null) initTts();
    }

    private void initTts() {
        mediaSession = new MediaSession(this, "TuLibroFlowTTS");
        mediaSession.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { resumeTts(); }
            @Override public void onPause() { pauseTts(); }
            @Override public void onStop() { stopTtsCenter(); }
            @Override public void onSkipToNext() { skipTts(1); }
            @Override public void onSkipToPrevious() { skipTts(-1); }
        });
        mediaSession.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS
                | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        tts = new TextToSpeech(this, status -> {
            ttsReady = status == TextToSpeech.SUCCESS;
            if (ttsReady) {
                int r = tts.setLanguage(new Locale("es", "MX"));
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED)
                    tts.setLanguage(new Locale("es"));
                applyTtsSettings();
                String savedVoice = prefs.getString("ttsVoice", "");
                if (!savedVoice.isEmpty() && tts.getVoices() != null) {
                    for (Voice v : tts.getVoices())
                        if (v.getName().equals(savedVoice)) { tts.setVoice(v); break; }
                }
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String id) {
                        handler.post(() -> updateTtsCenter(true));
                    }
                    @Override public void onDone(String id) {
                        handler.post(() -> {
                            if (!ttsPlaying) return;
                            if (ttsIndex < ttsChunks.size() - 1) {
                                ttsIndex++;
                                speakTtsChunk();
                            } else if (unit < chapterTexts.size() - 1
                                    && prefs.getBoolean("ttsAutoNext", true)) {
                                goToUnit(unit + 1, 0);
                                handler.postDelayed(() -> speakChapter(), 350);
                            } else {
                                ttsPlaying = false;
                                updateTtsCenter(false);
                                toast("🔊 Fin de la lectura");
                            }
                        });
                    }
                    @Override public void onError(String id) {
                        handler.post(() -> { ttsPlaying = false; updateTtsCenter(false); });
                    }
                });
            }
        });
    }
    private int appliedTtsRate = -1, appliedTtsPitch = -1;
    private void applyTtsSettings() {
        if (!ttsReady) return;
        int rate = prefs.getInt("ttsRate", 100);
        int pitch = prefs.getInt("ttsPitch", 100);
        // Solo cuando cambian: cada parte leída ya no hace dos llamadas
        // extra al motor de voz.
        if (rate != appliedTtsRate) { tts.setSpeechRate(rate / 100f); appliedTtsRate = rate; }
        if (pitch != appliedTtsPitch) { tts.setPitch(pitch / 100f); appliedTtsPitch = pitch; }
    }
    private String lastTtsMetaKey = "";
    private void updateTtsCenter(boolean playing) {
        if (mediaSession == null) return;
        String title = current == null ? "Tu Libro Flow" : current.title;
        String chapter = unit < chapterTitles.size() ? chapterTitles.get(unit) : "Capítulo " + (unit + 1);
        String metaKey = title + "|" + chapter;
        if (!metaKey.equals(lastTtsMetaKey)) {
            lastTtsMetaKey = metaKey;
            mediaSession.setMetadata(new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, chapter)
                    .putString(MediaMetadata.METADATA_KEY_ALBUM, "Tu Libro Flow · Voz")
                    .build());
        }
        long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
                | PlaybackState.ACTION_STOP | PlaybackState.ACTION_SKIP_TO_NEXT
                | PlaybackState.ACTION_SKIP_TO_PREVIOUS;
        mediaSession.setPlaybackState(new PlaybackState.Builder()
                .setActions(actions)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                        ttsIndex, 1f)
                .build());
        mediaSession.setActive(true);
        if (ttsStatus != null) {
            ttsStatus.setText((playing ? "▶ Leyendo" : "⏸ En pausa")
                    + " · " + chapter + " · parte " + (ttsIndex + 1) + " de "
                    + Math.max(1, ttsChunks.size())
                    + "\nControles también en la notificación / centro multimedia del teléfono.");
        }
    }
    private void speakTtsChunk() {
        if (!ttsReady || ttsIndex >= ttsChunks.size()) return;
        applyTtsSettings();
        tts.speak(ttsChunks.get(ttsIndex), TextToSpeech.QUEUE_FLUSH, null, "tlf_" + unit + "_" + ttsIndex);
        highlightTtsChunk();
        updateTtsCenter(true);
    }
    // Resalta en el lector la parte que se está leyendo y la trae a la vista.
    private void highlightTtsChunk() {
        if (!prefs.getBoolean("ttsHighlight", true) || readerText == null
                || ttsIndex >= ttsChunks.size()) return;
        try {
            if (ttsBaseText == null) ttsBaseText = readerText.getText();
            String base = ttsBaseText.toString();
            String chunk = ttsChunks.get(ttsIndex).trim();
            String probe = chunk.length() > 60 ? chunk.substring(0, 60) : chunk;
            int start = base.indexOf(probe);
            if (start < 0 && probe.length() > 25) start = base.indexOf(probe.substring(0, 25));
            if (start < 0) return;
            int end = Math.min(base.length(), start + Math.max(probe.length(), chunk.length()));
            SpannableStringBuilder sb = new SpannableStringBuilder(ttsBaseText);
            Theme t = theme();
            sb.setSpan(new BackgroundColorSpan(Color.argb(70, Color.red(t.accent),
                    Color.green(t.accent), Color.blue(t.accent))),
                    start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            readerText.setText(sb);
            if (readerScroll != null && readerText.getLayout() != null) {
                int line = readerText.getLayout().getLineForOffset(start);
                int y = readerText.getLayout().getLineTop(line);
                readerScroll.post(() -> readerScroll.smoothScrollTo(0, Math.max(0, y - dp(80))));
            }
        } catch (Exception ignored) { }
    }
    private void clearTtsHighlight() {
        if (readerText != null && ttsBaseText != null) readerText.setText(ttsBaseText);
        ttsBaseText = null;
    }
    private void pauseTts() {
        clearTtsHighlight();
        if (tts != null) tts.stop();
        ttsPlaying = false;
        updateTtsCenter(false);
    }
    private void resumeTts() {
        ensureTts();
        if (ttsChunks.isEmpty()) { speakChapter(); return; }
        ttsPlaying = true;
        speakTtsChunk();
    }
    private void skipTts(int delta) {
        if (ttsChunks.isEmpty()) return;
        ttsIndex = Math.max(0, Math.min(ttsChunks.size() - 1, ttsIndex + delta));
        ttsPlaying = true;
        if (tts != null) tts.stop();
        speakTtsChunk();
    }
    private void stopTtsCenter() {
        clearTtsHighlight();
        ttsPlaying = false;
        handler.removeCallbacks(ttsSleepRunnable);
        if (tts != null) tts.stop();
        if (mediaSession != null) updateTtsCenter(false);
    }
    private final Runnable ttsSleepRunnable = () -> {
        stopTtsCenter();
        toast("🌙 Temporizador de voz: lectura detenida");
    };

    private void ttsDialog() {
        ensureTts();
        Theme t = theme();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(14), dp(22), dp(14));
        ttsStatus = tv(ttsReady
                ? (ttsPlaying ? "▶ Leyendo…" : "Centro de voz listo. Te leo el capítulo actual y sigo con el siguiente.")
                : "Preparando la voz del teléfono… si tarda, revisa Ajustes → Accesibilidad → Texto a voz.",
                15, t.text, false);
        box.addView(ttsStatus);
        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER);
        String[][] defs = {{"⏮", "prev", "Parte anterior"}, {"▶", "play", "Leer"},
                {"⏸", "pause", "Pausar voz"}, {"⏭", "next", "Parte siguiente"}, {"⏹", "stop", "Detener voz"}};
        for (String[] def : defs) {
            Button cb = btn(def[0], t.accent, t.onAccent);
            cb.setTextSize(18);
            cb.setContentDescription(def[2]);
            final String action = def[1];
            cb.setOnClickListener(v -> {
                switch (action) {
                    case "prev": skipTts(-1); break;
                    case "play": resumeTts(); break;
                    case "pause": pauseTts(); break;
                    case "next": skipTts(1); break;
                    case "stop": stopTtsCenter(); break;
                }
            });
            LinearLayout.LayoutParams cp = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT);
            cp.weight = 1; cp.rightMargin = dp(6);
            controls.addView(cb, cp);
        }
        LinearLayout.LayoutParams ctrlP = lpMatch(); ctrlP.topMargin = dp(14);
        box.addView(controls, ctrlP);

        TextView rateLab = tv("Velocidad: " + prefs.getInt("ttsRate", 100) + "%", 15, t.text, false);
        LinearLayout.LayoutParams rp = lpMatch(); rp.topMargin = dp(16);
        box.addView(rateLab, rp);
        SeekBar rate = seek();
        rate.setMax(150);
        rate.setProgress(prefs.getInt("ttsRate", 100) - 50);
        rate.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                int v = 50 + p;
                rateLab.setText("Velocidad: " + v + "%");
                prefs.edit().putInt("ttsRate", v).apply();
                applyTtsSettings();
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        box.addView(rate, lpMatch());

        TextView pitchLab = tv("Tono: " + prefs.getInt("ttsPitch", 100) + "%", 15, t.text, false);
        box.addView(pitchLab, rp);
        SeekBar pitch = seek();
        pitch.setMax(100);
        pitch.setProgress(prefs.getInt("ttsPitch", 100) - 50);
        pitch.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                int v = 50 + p;
                pitchLab.setText("Tono: " + v + "%");
                prefs.edit().putInt("ttsPitch", v).apply();
                applyTtsSettings();
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        box.addView(pitch, lpMatch());

        CheckBox autoNext = check();

        autoNext.setMinHeight(dp(48));
        autoNext.setText("Seguir con el siguiente capítulo");
        autoNext.setTextColor(t.text);
        autoNext.setChecked(prefs.getBoolean("ttsAutoNext", true));
        autoNext.setOnCheckedChangeListener((v, c) -> prefs.edit().putBoolean("ttsAutoNext", c).apply());
        box.addView(autoNext, lpMatch());
        CheckBox hl = check();
        hl.setMinHeight(dp(48));
        hl.setText("Resaltar en el lector lo que se está leyendo");
        hl.setTextColor(t.text);
        hl.setChecked(prefs.getBoolean("ttsHighlight", true));
        hl.setOnCheckedChangeListener((v, c) -> {
            prefs.edit().putBoolean("ttsHighlight", c).apply();
            if (!c) clearTtsHighlight(); else highlightTtsChunk();
        });
        box.addView(hl, lpMatch());

        Button voiceBtn = btn("🗣 Elegir voz del teléfono", t.surface, t.text);
        voiceBtn.setOnClickListener(v -> pickTtsVoice());
        box.addView(voiceBtn, optionLp());
        Button sleepBtn = btn("🌙 Temporizador para dormir", t.surface, t.text);
        sleepBtn.setOnClickListener(v -> {
            String[] opts = {"Sin temporizador", "10 minutos", "20 minutos", "30 minutos", "60 minutos"};
            int[] mins = {0, 10, 20, 30, 60};
            dlg().setTitle("🌙 Dormir la voz en…")
                    .setItems(opts, (d, i) -> {
                        handler.removeCallbacks(ttsSleepRunnable);
                        if (mins[i] > 0) {
                            handler.postDelayed(ttsSleepRunnable, mins[i] * 60_000L);
                            toast("🌙 La voz se detendrá en " + mins[i] + " minutos");
                        } else toast("Temporizador cancelado");
                    }).show();
        });
        box.addView(sleepBtn, optionLp());
        Button pronBtn = btn("🗣 Pronunciaciones personalizadas", t.surface, t.text);
        pronBtn.setOnClickListener(v -> ttsPronunciations());
        box.addView(pronBtn, optionLp());
        updateTtsCenter(ttsPlaying);

        dlg().setTitle("🔊 Centro de voz").setView(box)
                .setPositiveButton("▶ Leer capítulo", (d, i) -> speakChapter())
                .setNegativeButton("Cerrar", (d, i) -> ttsStatus = null)
                .setOnDismissListener(d -> ttsStatus = null)
                .show();
    }
    private void pickTtsVoice() {
        ensureTts();
        if (!ttsReady || tts.getVoices() == null || tts.getVoices().isEmpty()) {
            toast("La voz aún se está preparando; espera unos segundos y toca de nuevo");
            return;
        }
        List<Voice> voices = new ArrayList<>(tts.getVoices());
        voices.sort((a, b) -> a.getLocale().toString().compareTo(b.getLocale().toString()));
        String[] names = new String[voices.size()];
        for (int i = 0; i < voices.size(); i++) {
            Voice v = voices.get(i);
            names[i] = v.getLocale().getDisplayName(new Locale("es", "MX")) + " · " + v.getName();
        }
        dlg().setTitle("🗣 Voz").setItems(names, (d, i) -> {
            tts.setVoice(voices.get(i));
            prefs.edit().putString("ttsVoice", voices.get(i).getName()).apply();
            toast("✓ Voz cambiada");
            if (ttsPlaying) speakTtsChunk();
        }).show();
    }

    private void ttsPronunciations() {
        EditText input = input();
        input.setHint("Una por línea: palabra=pronunciación\nEjemplo: zakponeck=sakponek");
        input.setMinLines(5);
        input.setText(prefs.getString("ttsReplacements", ""));
        dlg().setTitle("🗣 Pronunciaciones personalizadas")
                .setMessage("La voz dirá la pronunciación que escribas. Una por línea con el formato palabra=pronunciación.")
                .setView(input)
                .setPositiveButton("Guardar", (d, i) -> {
                    prefs.edit().putString("ttsReplacements", input.getText().toString().trim()).apply();
                    toast("✓ Pronunciaciones guardadas");
                }).setNegativeButton("Cancelar", null).show();
    }
    private String cachedPronRules = null;
    private final List<Pattern> cachedPronPatterns = new ArrayList<>();
    private final List<String> cachedPronReplacements = new ArrayList<>();
    private String applyTtsPronunciations(String text) {
        String rules = prefs.getString("ttsReplacements", "");
        if (rules.trim().isEmpty()) return text;
        // Patrones compilados una vez por reglas, no por capítulo.
        if (!rules.equals(cachedPronRules)) {
            cachedPronRules = rules;
            cachedPronPatterns.clear();
            cachedPronReplacements.clear();
            for (String line : rules.split("\n")) {
                int eq = line.indexOf('=');
                if (eq <= 0) continue;
                String from = line.substring(0, eq).trim();
                String to = line.substring(eq + 1).trim();
                if (from.isEmpty() || to.isEmpty()) continue;
                try {
                    cachedPronPatterns.add(Pattern.compile(
                            "(?i)(?<![\\p{L}\\p{N}])" + Pattern.quote(from) + "(?![\\p{L}\\p{N}])"));
                    cachedPronReplacements.add(Matcher.quoteReplacement(to));
                } catch (Exception ignored) { }
            }
        }
        String out = text;
        for (int i = 0; i < cachedPronPatterns.size(); i++)
            out = cachedPronPatterns.get(i).matcher(out).replaceAll(cachedPronReplacements.get(i));
        return out;
    }

    private void speakChapter() {
        ensureTts();
        if (!ttsReady) {
            toast("Preparando la voz del teléfono… toca «Leer capítulo» de nuevo en unos segundos");
            return;
        }
        if (unit >= chapterTexts.size()) return;
        String text = applyTtsPronunciations(chapterTexts.get(unit));
        ttsChunks.clear();
        // Partes por frases para poder pausar, reanudar y saltar con MediaSession.
        Matcher m = Pattern.compile("[^.!?…\n]+[.!?…]*\s*").matcher(text);
        StringBuilder cur = new StringBuilder();
        while (m.find()) {
            String part = m.group();
            if (cur.length() + part.length() > 900 && cur.length() > 0) {
                ttsChunks.add(cur.toString().trim());
                cur = new StringBuilder();
            }
            cur.append(part);
        }
        if (cur.length() > 0) ttsChunks.add(cur.toString().trim());
        if (ttsChunks.isEmpty()) ttsChunks.add(text);
        ttsIndex = 0;
        ttsPlaying = true;
        if (tts != null) tts.stop();
        speakTtsChunk();
        toast("🔊 Leyendo capítulo " + (unit + 1) + "…");
    }

    // ---------- Respaldo ----------
    private void exportBackup() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "tu-libro-flow-respaldo.json");
        startActivityForResult(i, REQ_EXPORT);
    }

    private void writeBackup(Uri uri) {
        try {
            JSONObject root = new JSONObject();
            root.put("app", "Tu Libro Flow");
            root.put("version", 1);
            JSONArray arr = new JSONArray();
            for (Book b : books) arr.put(b.toJson());
            root.put("books", arr);
            JSONArray marks = new JSONArray();
            for (Bookmark m : bookmarks) marks.put(m.toJson());
            root.put("bookmarks", marks);
            JSONObject pr = new JSONObject();
            for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) pr.put(e.getKey(), e.getValue());
            root.put("prefs", pr);
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                out.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
            }
            toast("✓ Respaldo guardado (progreso, marcadores y ajustes; no incluye los archivos de los libros)");
        } catch (Exception e) { toast("No se pudo guardar: " + e.getMessage()); }
    }

    private void importBackupPick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        startActivityForResult(i, REQ_BACKUP);
    }

    private void readBackup(Uri uri) {
        new Thread(() -> {
            try {
                byte[] respaldo;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    respaldo = readCapped(in, 16 * 1024 * 1024);
                }
                if (respaldo == null)
                    throw new Exception("respaldo demasiado grande (más de 16 MB)");
                JSONObject root = new JSONObject(new String(respaldo, StandardCharsets.UTF_8));
                int restored = 0;
                JSONArray arr = root.optJSONArray("books");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        Book saved = Book.fromJson(arr.getJSONObject(i));
                        for (Book b : books) {
                            if (b.title.equals(saved.title) && b.format.equals(saved.format)) {
                                b.progress = saved.progress; b.unit = saved.unit;
                                b.unitRatio = saved.unitRatio; b.favorite = saved.favorite;
                                b.finished = saved.finished; b.readingMillis = saved.readingMillis;
                                restored++;
                            }
                        }
                    }
                }
                JSONArray marks = root.optJSONArray("bookmarks");
                int marksAdded = 0;
                if (marks != null) {
                    for (int i = 0; i < marks.length(); i++) {
                        Bookmark m = Bookmark.fromJson(marks.getJSONObject(i));
                        // Reasigna al libro local con el mismo título si hace falta
                        boolean exists = false;
                        for (Bookmark old : bookmarks) if (old.id.equals(m.id)) exists = true;
                        if (!exists) { bookmarks.add(m); marksAdded++; }
                    }
                }
                final int r = restored, ma = marksAdded;
                handler.post(() -> {
                    saveData(); showLibrary();
                    toast("✓ Respaldo importado: progreso de " + r + " libro(s), " + ma + " marcador(es)");
                });
            } catch (Exception e) {
                handler.post(() -> toast("No se pudo importar el respaldo: " + e.getMessage()));
            }
        }).start();
    }


    // ---------- v1.3: formatos, OPDS, WebDAV y herramientas ----------
    private List<String> comicImages(Book b, File f) throws Exception {
        if (b.format.equals("CBR")) {
            // junrar usa java.nio.file e Instant (API 26): en Android 7 el
            // resto de formatos sí funciona, CBR/RAR pide Android 8+.
            if (Build.VERSION.SDK_INT < 26)
                throw new Exception("CBR/RAR necesita Android 8 o superior en este equipo; "
                        + "EPUB, PDF, TXT y CBZ sí funcionan aquí");
            return cbrImages(f);
        }
        return cbzImages(f);
    }
    private List<String> cbrImages(File f) throws Exception {
        List<String> imgs = new ArrayList<>();
        ArchiveOptions opts = ArchiveOptions.builder().maxDictionarySize(512L * 1024 * 1024).build();
        try (Archive archive = new Archive(f, opts)) {
            if (archive.isPasswordProtected()) throw new Exception("el CBR/RAR tiene contraseña");
            for (FileHeader h : archive.getFileHeaders()) {
                String name = h.getFileName();
                if (!h.isDirectory() && name != null && isImage(name) && !name.contains("__MACOSX"))
                    imgs.add(name);
            }
        }
        imgs.sort((a, b) -> naturalCompare(a, b));
        if (imgs.isEmpty()) throw new Exception("CBR/RAR sin imágenes (¿es un cómic RAR4/RAR5?)");
        return imgs;
    }
    private byte[] readComicEntry(Book b, File f, String entry, int maxBytes) {
        if (!b.format.equals("CBR")) return readZipEntry(f, entry, maxBytes);
        if (Build.VERSION.SDK_INT < 26) return null; // ver comicImages
        try {
            ArchiveOptions opts = ArchiveOptions.builder().maxDictionarySize(512L * 1024 * 1024).build();
            try (Archive archive = new Archive(f, opts)) {
                for (FileHeader h : archive.getFileHeaders()) {
                    if (entry.equals(h.getFileName())) {
                        if (h.isEncrypted()) return null;
                        // Tope DURANTE la extracción: antes la página
                        // entraba entera en memoria y el tamaño se
                        // miraba después (página gigante = cierre).
                        ByteArrayOutputStream out = new ByteArrayOutputStream() {
                            @Override public synchronized void write(byte[] b, int off, int len) {
                                if (size() + len > maxBytes)
                                    throw new IllegalStateException("página demasiado grande");
                                super.write(b, off, len);
                            }
                            @Override public synchronized void write(int b) {
                                if (size() + 1 > maxBytes)
                                    throw new IllegalStateException("página demasiado grande");
                                super.write(b);
                            }
                        };
                        archive.extractFile(h, out);
                        return out.toByteArray();
                    }
                }
            }
        } catch (Exception ignored) { }
        return null;
    }

    private String specialText(byte[] bytes) {
        try {
            if (bytes.length > 4 && bytes[0] == 'P' && bytes[1] == 'K') {
                // DOCX (word/document.xml) u ODT (content.xml)
                try (ZipInputStream zin = new ZipInputStream(new java.io.ByteArrayInputStream(bytes))) {
                    ZipEntry e;
                    while ((e = zin.getNextEntry()) != null) {
                        String n = e.getName().toLowerCase(Locale.ROOT);
                        if (n.equals("word/document.xml") || n.equals("content.xml")) {
                            byte[] xmlBytes = readCapped(zin, 24 * 1024 * 1024);
                            if (xmlBytes == null) return null;
                            String xml = new String(xmlBytes, StandardCharsets.UTF_8);
                            xml = xml.replaceAll("(?i)</(w:p|text:p|text:h)>", "\n\n");
                            xml = xml.replaceAll("(?i)<(w:tab|text:tab)[^>]*/>", "\t");
                            xml = xml.replaceAll("(?i)<(w:br|text:line-break)[^>]*/>", "\n");
                            return decodeEntities(xml.replaceAll("<[^>]+>", ""))
                                    .replaceAll("[ \t]+", " ").replaceAll("\n{3,}", "\n\n").trim();
                        }
                    }
                }
                return null;
            }
            String head = new String(bytes, 0, Math.min(bytes.length, 16), StandardCharsets.ISO_8859_1);
            if (head.startsWith("{\\rtf")) return rtfToText(new String(bytes, StandardCharsets.ISO_8859_1));
            if (bytes.length > 68 && new String(bytes, 60, 8, StandardCharsets.ISO_8859_1).startsWith("BOOKMOBI"))
                return mobiToText(bytes);
        } catch (Exception ignored) { }
        return null;
    }
    private String rtfToText(String rtf) {
        String s = rtf.replaceAll("(?is)\\{\\\\(fonttbl|colortbl|stylesheet|info|pict)[^{}]*(\\{[^{}]*\\}[^{}]*)*\\}", " ");
        s = s.replaceAll("\\\\par[d]?\\b", "\n\n").replaceAll("\\\\line\\b", "\n").replaceAll("\\\\tab\\b", "\t");
        Matcher m = Pattern.compile("\\\\'([0-9a-fA-F]{2})").matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement(
                String.valueOf((char) Integer.parseInt(m.group(1), 16))));
        m.appendTail(sb); s = sb.toString();
        m = Pattern.compile("\\\\u(-?\\d+)\\??").matcher(s);
        sb = new StringBuffer();
        while (m.find()) {
            int code = Integer.parseInt(m.group(1));
            if (code < 0) code += 65536;
            m.appendReplacement(sb, Matcher.quoteReplacement(String.valueOf((char) code)));
        }
        m.appendTail(sb);
        return sb.toString().replaceAll("\\\\[a-zA-Z]+-?\\d* ?", "")
                .replace("{", "").replace("}", "").replaceAll("\n{3,}", "\n\n").trim();
    }
    private int be16(byte[] b, int o) { return ((b[o] & 0xFF) << 8) | (b[o+1] & 0xFF); }
    private int be32(byte[] b, int o) { return ((b[o]&0xFF)<<24)|((b[o+1]&0xFF)<<16)|((b[o+2]&0xFF)<<8)|(b[o+3]&0xFF); }
    private String mobiToText(byte[] data) throws Exception {
        int numRecords = be16(data, 76);
        if (numRecords < 2) throw new Exception("MOBI sin registros");
        int[] offsets = new int[numRecords + 1];
        for (int i = 0; i < numRecords; i++) offsets[i] = be32(data, 78 + i * 8);
        offsets[numRecords] = data.length;
        int r0 = offsets[0];
        int compression = be16(data, r0);
        int textRecords = be16(data, r0 + 8);
        int encryption = be16(data, r0 + 12);
        if (encryption != 0) throw new Exception("MOBI con DRM/cifrado no se puede abrir");
        // Banderas extra al final de cada registro (MOBI header)
        int extraFlags = 0;
        if (r0 + 16 + 4 <= data.length && "MOBI".equals(new String(data, r0 + 16, 4, StandardCharsets.ISO_8859_1))) {
            int headerLen = be32(data, r0 + 20);
            int extraPos = r0 + 16 + 0xF0;
            if (headerLen >= 0xF4 && extraPos + 2 <= data.length) extraFlags = be16(data, extraPos) & 0xFFFE;
        }
        ByteArrayOutputStream html = new ByteArrayOutputStream();
        for (int i = 1; i <= textRecords && i < numRecords; i++) {
            int start = offsets[i], end = offsets[i + 1];
            int trim = 0;
            if (extraFlags != 0 && end > start) {
                int flags = extraFlags;
                while (flags > 0) {
                    if ((flags & 1) != 0) {
                        int pos = end - 1, size = 0, shift = 0;
                        while (pos >= start && shift < 28) {
                            int by = data[pos--] & 0xFF;
                            size |= (by & 0x7F) << shift; shift += 7;
                            if ((by & 0x80) != 0) break;
                        }
                        trim += size;
                    }
                    flags >>= 1;
                }
                if ((extraFlags & 1) != 0) trim += 1; // multibyte final aprox.
            }
            end = Math.max(start, end - trim);
            if (compression == 2) html.write(palmDocDecompress(data, start, end));
            else if (compression == 1) html.write(data, start, end - start);
            else throw new Exception("MOBI con compresión HUFF/CDIC no soportada");
            if (html.size() > 24 * 1024 * 1024)
                throw new Exception("MOBI demasiado grande (más de 24 MB de texto)");
        }
        String text = new String(html.toByteArray(), StandardCharsets.UTF_8);
        if (text.contains("\uFFFD")) text = new String(html.toByteArray(), Charset.forName("windows-1252"));
        text = text.replaceAll("(?i)<mbp:pagebreak[^>]*>", "\n\nCapítulo\n\n");
        return htmlToText(text);
    }
    private byte[] palmDocDecompress(byte[] data, int start, int end) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int i = start;
        while (i < end) {
            int c = data[i++] & 0xFF;
            if (c >= 1 && c <= 8) {
                int n = Math.min(c, end - i);
                out.write(data, i, n); i += n;
            } else if (c < 0x80) {
                out.write(c);
            } else if (c >= 0xC0) {
                out.write(' '); out.write(c ^ 0x80);
            } else {
                if (i >= end) break;
                int c2 = data[i++] & 0xFF;
                int dist = ((c << 8) | c2) >> 3 & 0x7FF;
                int len = (c2 & 7) + 3;
                byte[] cur = out.toByteArray();
                if (dist == 0 || dist > cur.length) break;
                for (int k = 0; k < len; k++) {
                    cur = out.toByteArray();
                    out.write(cur[cur.length - dist]);
                }
            }
        }
        return out.toByteArray();
    }

    private CharSequence epubRichText(String html, String chapterHref) {
        if (html == null || html.isEmpty()) return "";
        String clean = Pattern.compile("<(script|style)[^>]*>.*?</\\1>",
                Pattern.DOTALL | Pattern.CASE_INSENSITIVE).matcher(html).replaceAll(" ");
        SpannableStringBuilder out = new SpannableStringBuilder();
        Matcher blocks = Pattern.compile("<(h[1-6]|p|div|li|blockquote)([^>]*)>(.*?)</\\1>",
                Pattern.DOTALL | Pattern.CASE_INSENSITIVE).matcher(clean);
        boolean any = false;
        while (blocks.find()) {
            any = true;
            appendEpubBlock(out, blocks.group(1).toLowerCase(Locale.ROOT),
                    blocks.group(2), blocks.group(3), chapterHref);
        }
        if (!any) appendEpubBlock(out, "p", "", clean, chapterHref);
        return out;
    }
    private void appendEpubBlock(SpannableStringBuilder out, String tag, String attrs,
                                 String inner, String chapterHref) {
        String lowAttrs = attrs == null ? "" : attrs.toLowerCase(Locale.ROOT);
        boolean center = lowAttrs.contains("center") || tag.startsWith("h");
        boolean right = lowAttrs.contains("right") && !center;
        // Imágenes del bloque, en su propio párrafo centrado y a tamaño correcto.
        Matcher imgs = Pattern.compile("<img[^>]*>", Pattern.CASE_INSENSITIVE).matcher(inner);
        List<String> srcs = new ArrayList<>();
        while (imgs.find()) {
            String src = attr(imgs.group(), "src");
            if (src != null) srcs.add(src);
        }
        String textInner = imgs.replaceAll(" ");
        textInner = Pattern.compile("<br\\s*/?>", Pattern.CASE_INSENSITIVE).matcher(textInner).replaceAll("\n");
        // Negrita/cursiva simples
        List<Object[]> spans = new ArrayList<>(); // inicio, fin, estilo
        StringBuilder plain = new StringBuilder();
        Matcher tokens = Pattern.compile("<(/?)(b|strong|i|em)[^>]*>|([^<]+)|<[^>]+>",
                Pattern.CASE_INSENSITIVE).matcher(textInner);
        int boldStart = -1, italicStart = -1;
        while (tokens.find()) {
            if (tokens.group(3) != null) {
                plain.append(decodeEntities(tokens.group(3)));
            } else if (tokens.group(2) != null) {
                boolean close = "/".equals(tokens.group(1));
                String t = tokens.group(2).toLowerCase(Locale.ROOT);
                if (t.equals("b") || t.equals("strong")) {
                    if (!close && boldStart < 0) boldStart = plain.length();
                    if (close && boldStart >= 0) { spans.add(new Object[]{boldStart, plain.length(), Typeface.BOLD}); boldStart = -1; }
                } else {
                    if (!close && italicStart < 0) italicStart = plain.length();
                    if (close && italicStart >= 0) { spans.add(new Object[]{italicStart, plain.length(), Typeface.ITALIC}); italicStart = -1; }
                }
            }
        }
        String text = plain.toString().replaceAll("[ \t]+", " ").replaceAll("\n[ ]+", "\n").trim();
        if (!text.isEmpty()) {
            int start = out.length();
            out.append(text).append("\n\n");
            int end = start + text.length();
            if (center) out.setSpan(new AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER),
                    start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            else if (right) out.setSpan(new AlignmentSpan.Standard(Layout.Alignment.ALIGN_OPPOSITE),
                    start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (tag.startsWith("h")) {
                float scale = tag.equals("h1") ? 1.5f : tag.equals("h2") ? 1.32f : 1.18f;
                out.setSpan(new RelativeSizeSpan(scale), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            // Los spans internos se calcularon sobre el texto sin recortar; se aplican
            // solo si caen dentro del bloque ya recortado (aproximación segura).
            for (Object[] sp : spans) {
                int a = start + (Integer) sp[0], b = start + (Integer) sp[1];
                if (a >= start && b <= end && b > a)
                    out.setSpan(new StyleSpan((Integer) sp[2]), a, b, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        for (String src : srcs) {
            Bitmap bmp = epubImageBitmap(src, chapterHref);
            if (bmp == null) continue;
            int start = out.length();
            out.append("\uFFFC").append("\n\n");
            android.graphics.drawable.BitmapDrawable dr =
                    new android.graphics.drawable.BitmapDrawable(getResources(), bmp);
            dr.setBounds(0, 0, bmp.getWidth(), bmp.getHeight());
            if (eink()) {
                ColorMatrix cm = new ColorMatrix(); cm.setSaturation(0);
                dr.setColorFilter(new ColorMatrixColorFilter(cm));
            }
            out.setSpan(new ImageSpan(dr, ImageSpan.ALIGN_BASELINE), start, start + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            out.setSpan(new AlignmentSpan.Standard(Layout.Alignment.ALIGN_CENTER),
                    start, start + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }
    private Bitmap epubImageBitmap(String src, String chapterHref) {
        try {
            String base = chapterHref != null && chapterHref.contains("/")
                    ? chapterHref.substring(0, chapterHref.lastIndexOf('/') + 1) : "";
            String entry = resolvePath(base, src);
            byte[] bytes = readZipEntry(bookFile(current), entry, 16 * 1024 * 1024);
            if (bytes == null) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
            if (o.outWidth <= 0) return null;
            int avail = Math.max(dp(200), getResources().getDisplayMetrics().widthPixels
                    - readerSidePaddingPx() * 2 - dp(8));
            int sample = 1;
            while (o.outWidth / (sample * 2) >= avail
                    || o.outHeight / (sample * 2) >= avail * 3) sample *= 2;
            o.inJustDecodeBounds = false; o.inSampleSize = sample;
            Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
            if (bmp == null) return null;
            // Tamaño correcto: nunca deformar; iconos chicos no se estiran a pantalla
            // completa y las ilustraciones grandes se ajustan al ancho de lectura.
            int targetW;
            if (bmp.getWidth() > avail) targetW = avail;
            else if (bmp.getWidth() >= avail / 2) targetW = bmp.getWidth();
            else targetW = Math.min(avail, bmp.getWidth() * 2);
            if (targetW != bmp.getWidth()) {
                int targetH = Math.max(1, bmp.getHeight() * targetW / bmp.getWidth());
                bmp = Bitmap.createScaledBitmap(bmp, targetW, targetH, true);
            }
            return bmp;
        } catch (Exception e) { return null; }
    }

    private void editMetadata(Book b) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(10), dp(22), dp(10));
        EditText title = input(); title.setHint("Título"); title.setText(b.title);
        EditText author = input(); author.setHint("Autor"); author.setText(b.author);
        EditText series = input(); series.setHint("Serie / saga (opcional)"); series.setText(b.series);
        box.addView(title, lpMatch()); box.addView(author, lpMatch()); box.addView(series, lpMatch());
        dlg().setTitle("✏ Editar datos del libro").setView(box)
                .setPositiveButton("Guardar", (d, i) -> {
                    if (!title.getText().toString().trim().isEmpty())
                        b.title = title.getText().toString().trim();
                    b.author = author.getText().toString().trim();
                    b.series = series.getText().toString().trim();
                    if (!b.series.isEmpty() && b.collection.isEmpty()) b.collection = b.series;
                    saveData(); showLibrary(); toast("✓ Datos actualizados");
                }).setNegativeButton("Cancelar", null).show();
    }

    private void importFont(Uri uri) {
        new Thread(() -> {
            try {
                File dir = new File(getFilesDir(), "fonts"); if (!dir.exists()) dir.mkdirs();
                File dest = new File(dir, "custom-font.ttf");
                long total = 0;
                try (InputStream in = getContentResolver().openInputStream(uri);
                     OutputStream out = new FileOutputStream(dest)) {
                    byte[] buf = new byte[65536]; int n;
                    while ((n = in.read(buf)) > 0) { out.write(buf, 0, n); total += n; if (total > 20*1024*1024) throw new Exception("fuente demasiado grande"); }
                }
                Typeface tf = Typeface.createFromFile(dest);
                if (tf == null) throw new Exception("no es una fuente TTF/OTF válida");
                prefs.edit().putBoolean("customFont", true).apply();
                handler.post(() -> { applyTextSettings(); toast("✓ Fuente importada y aplicada"); });
            } catch (Exception e) {
                handler.post(() -> toast("No se pudo importar la fuente: " + e.getMessage()));
            }
        }).start();
    }
    private Typeface readerTypeface() {
        if (prefs.getBoolean("customFont", false)) {
            File f = new File(getFilesDir(), "fonts/custom-font.ttf");
            if (f.exists()) {
                try { return Typeface.createFromFile(f); } catch (Exception ignored) { }
            }
        }
        int fam = rInt("fontFamily", 0);
        return fam == 1 ? Typeface.SANS_SERIF : fam == 2 ? Typeface.MONOSPACE : Typeface.SERIF;
    }

    private void searchAllBooks() {
        EditText q = input();
        q.setHint("Palabra o frase en todos tus libros…");
        dlg().setTitle("🔍 Buscar en todos los libros").setView(q)
                .setPositiveButton("Buscar", (d, i) -> {
                    String needle = q.getText().toString().trim().toLowerCase(Locale.ROOT);
                    if (needle.isEmpty()) return;
                    toast("Buscando en tu biblioteca…");
                    new Thread(() -> {
                        List<String> labels = new ArrayList<>();
                        List<Object[]> hits = new ArrayList<>();
                        for (Book b : new ArrayList<>(books)) {
                            if (b.hidden && !privateUnlocked) continue;
                            if (isPageFormat(b) || b.format.equals("PDF")) continue;
                            try {
                                List<String> texts = new ArrayList<>();
                                if (b.format.equals("EPUB")) texts = parseEpub(bookFile(b), true).chapterTexts;
                                else for (String[] ch : parseTxt(bookFile(b))) texts.add(ch[1]);
                                for (int c = 0; c < texts.size() && hits.size() < 80; c++) {
                                    String low = texts.get(c).toLowerCase(Locale.ROOT);
                                    int pos = low.indexOf(needle);
                                    if (pos >= 0) {
                                        int from = Math.max(0, pos - 35);
                                        int to = Math.min(texts.get(c).length(), pos + needle.length() + 35);
                                        labels.add("📚 " + b.title + " · Cap. " + (c + 1) + ": …"
                                                + texts.get(c).substring(from, to).replace("\n", " ") + "…");
                                        double ratio = texts.get(c).length() > 0
                                                ? (double) pos / texts.get(c).length() : 0;
                                        hits.add(new Object[]{b, c, Math.max(0, ratio - 0.02)});
                                    }
                                }
                            } catch (Exception ignored) { }
                            if (hits.size() >= 80) break;
                        }
                        handler.post(() -> {
                            if (hits.isEmpty()) { toast("Sin resultados en tus libros"); return; }
                            dlg().setTitle(hits.size() + " resultado(s)")
                                    .setItems(labels.toArray(new String[0]), (d2, which) -> {
                                        Object[] hit = hits.get(which);
                                        Book b = (Book) hit[0];
                                        b.unit = (Integer) hit[1];
                                        b.unitRatio = (Double) hit[2];
                                        openBook(b);
                                    }).show();
                        });
                    }).start();
                }).setNegativeButton("Cancelar", null).show();
    }

    private void showDuplicates() {
        Map<String, List<Book>> groups = new HashMap<>();
        for (Book b : books) {
            String key = b.format + "|" + b.size + "|" + b.title.trim().toLowerCase(Locale.ROOT);
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(b);
        }
        List<Book> dups = new ArrayList<>();
        for (List<Book> g : groups.values()) if (g.size() > 1) dups.addAll(g.subList(1, g.size()));
        if (dups.isEmpty()) { toast("✓ No hay duplicados exactos (mismo título, formato y tamaño)"); return; }
        StringBuilder sb = new StringBuilder();
        for (Book b : dups) sb.append("• ").append(b.title).append(" (").append(b.format)
                .append(", ").append(humanSize(b.size)).append(")\n");
        dlg().setTitle("🧹 Duplicados (" + dups.size() + ")")
                .setMessage("Se conserva la primera copia de cada libro. Se eliminarían:\n\n" + sb)
                .setPositiveButton("Eliminar duplicados", (d, i) -> {
                    for (Book b : dups) {
                        if (b.sourcePath == null || b.sourcePath.isEmpty()) bookFile(b).delete();
                        if (!b.coverName.isEmpty()) new File(coversDir(), b.coverName).delete();
                        removeBookExtras(b);
                        books.remove(b);
                    }
                    saveData(); showLibrary(); toast("✓ Duplicados eliminados");
                }).setNegativeButton("Cancelar", null).show();
    }

    private String httpGet(String url, String user, String pass) throws Exception {
        if (user != null && !user.isEmpty() && !UrlSafety.credentialsAllowed(url))
            throw new Exception("no mando usuario/contraseña por http:// fuera de tu red local; usa https://");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "TuLibroFlow/1.3");
        if (user != null && !user.isEmpty()) {
            String auth = android.util.Base64.encodeToString(
                    (user + ":" + (pass == null ? "" : pass)).getBytes(StandardCharsets.UTF_8),
                    android.util.Base64.NO_WRAP);
            c.setRequestProperty("Authorization", "Basic " + auth);
        }
        int code = c.getResponseCode();
        InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
        byte[] body = in == null ? new byte[0] : readCapped(in, 8 * 1024 * 1024);
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
        if (body == null) throw new Exception("respuesta demasiado grande (más de 8 MB)");
        return new String(body, StandardCharsets.UTF_8);
    }
    private void opdsDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(10), dp(22), dp(10));
        box.addView(tv("Catálogos OPDS gratuitos: pega la URL del catálogo (por ejemplo el de Project Gutenberg o tu servidor Calibre) y descarga EPUB/PDF directo a tu biblioteca. Prefiere https://; por http:// el catálogo viaja sin cifrar.", 14, theme().text, false));
        EditText url = input();
        url.setHint("https://…/opds");
        url.setText(prefs.getString("opdsUrl", "https://www.gutenberg.org/ebooks.opds/"));
        box.addView(url, lpMatch());
        dlg().setTitle("🌐 Catálogos OPDS").setView(box)
                .setPositiveButton("Abrir catálogo", (d, i) -> {
                    String u = url.getText().toString().trim();
                    if (u.isEmpty()) return;
                    prefs.edit().putString("opdsUrl", u).apply();
                    opdsFetch(u);
                }).setNegativeButton("Cancelar", null).show();
    }
    private void opdsFetch(String url) {
        toast("Abriendo catálogo OPDS…");
        new Thread(() -> {
            try {
                String xml = httpGet(url, null, null);
                List<String> labels = new ArrayList<>();
                List<String[]> links = new ArrayList<>(); // título, href, tipo
                Matcher entries = Pattern.compile("<entry>(.*?)</entry>",
                        Pattern.DOTALL | Pattern.CASE_INSENSITIVE).matcher(xml);
                while (entries.find() && labels.size() < 100) {
                    String entry = entries.group(1);
                    Matcher tm = Pattern.compile("<title[^>]*>(.*?)</title>",
                            Pattern.DOTALL | Pattern.CASE_INSENSITIVE).matcher(entry);
                    String title = tm.find() ? cleanXml(tm.group(1)).trim() : "Sin título";
                    Matcher lm = Pattern.compile("<link\\s+([^>]*?)/?>", Pattern.CASE_INSENSITIVE).matcher(entry);
                    String best = null, bestType = "", nav = null;
                    while (lm.find()) {
                        String attrs = lm.group(1);
                        String href = attr(attrs, "href"), type = attr(attrs, "type"), rel = attr(attrs, "rel");
                        if (href == null) continue;
                        String low = (type == null ? "" : type.toLowerCase(Locale.ROOT));
                        String lowHref = href.toLowerCase(Locale.ROOT);
                        if (low.contains("epub") || lowHref.endsWith(".epub")) { best = href; bestType = "EPUB"; }
                        else if (best == null && (low.contains("pdf") || lowHref.endsWith(".pdf"))) { best = href; bestType = "PDF"; }
                        else if (nav == null && low.contains("atom+xml")) nav = href;
                        else if (nav == null && rel != null && rel.contains("subsection")) nav = href;
                    }
                    if (best != null) { labels.add("⬇ " + title + " (" + bestType + ")"); links.add(new String[]{title, best, bestType}); }
                    else if (nav != null) { labels.add("📁 " + title); links.add(new String[]{title, nav, "NAV"}); }
                }
                handler.post(() -> {
                    if (labels.isEmpty()) { toast("El catálogo no traía libros descargables"); return; }
                    dlg().setTitle("🌐 OPDS")
                            .setItems(labels.toArray(new String[0]), (d, which) -> {
                                String[] link = links.get(which);
                                String abs = resolveUrl(url, link[1]);
                                if (link[2].equals("NAV")) opdsFetch(abs);
                                else opdsDownload(link[0], abs, link[2]);
                            }).show();
                });
            } catch (Exception e) {
                handler.post(() -> toast("No se pudo abrir el OPDS: " + e.getMessage()));
            }
        }).start();
    }
    private String resolveUrl(String base, String href) {
        try { return new URL(new URL(base), href).toString(); }
        catch (Exception e) { return href; }
    }
    private void opdsDownload(String title, String url, String format) {
        toast("Descargando «" + title + "»…");
        new Thread(() -> {
            try {
                Book b = new Book();
                b.format = format; b.title = title;
                b.fileName = b.id + "." + format.toLowerCase(Locale.ROOT);
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(15000); c.setReadTimeout(60000);
                c.setRequestProperty("User-Agent", "TuLibroFlow/1.3");
                long total = 0;
                try (InputStream in = c.getInputStream();
                     OutputStream out = new FileOutputStream(bookFile(b))) {
                    byte[] buf = new byte[65536]; int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n); total += n;
                        if (total > 300L*1024*1024) throw new Exception("libro demasiado grande");
                    }
                }
                b.size = total;
                try { extractMetadata(b); } catch (Exception ignored) { }
                books.add(0, b);
                handler.post(() -> { saveData(); showLibrary(); toast("✓ «" + b.title + "» agregado desde OPDS"); });
            } catch (Exception e) {
                handler.post(() -> toast("No se pudo descargar: " + e.getMessage()));
            }
        }).start();
    }

    private String backupJson() throws Exception {
        JSONObject root = new JSONObject();
        root.put("app", "Tu Libro Flow"); root.put("version", 2);
        JSONArray arr = new JSONArray();
        for (Book b : books) arr.put(b.toJson());
        root.put("books", arr);
        JSONArray marks = new JSONArray();
        for (Bookmark m : bookmarks) marks.put(m.toJson());
        root.put("bookmarks", marks);
        JSONArray hs = new JSONArray();
        for (Highlight h : highlights) hs.put(h.toJson());
        root.put("highlights", hs);
        return root.toString(2);
    }
    private int applyBackupJson(String json) throws Exception {
        JSONObject root = new JSONObject(json);
        int restored = 0;
        JSONArray arr = root.optJSONArray("books");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                Book saved = Book.fromJson(arr.getJSONObject(i));
                for (Book b : books) {
                    if (b.title.equals(saved.title) && b.format.equals(saved.format)) {
                        b.progress = saved.progress; b.unit = saved.unit;
                        b.unitRatio = saved.unitRatio; b.favorite = saved.favorite;
                        b.finished = saved.finished; b.readingMillis = saved.readingMillis;
                        b.collection = saved.collection; b.tags = saved.tags; b.series = saved.series;
                        restored++;
                    }
                }
            }
        }
        JSONArray marks = root.optJSONArray("bookmarks");
        if (marks != null) for (int i = 0; i < marks.length(); i++) {
            Bookmark m = Bookmark.fromJson(marks.getJSONObject(i));
            boolean exists = false;
            for (Bookmark old : bookmarks) if (old.id.equals(m.id)) exists = true;
            if (!exists) bookmarks.add(m);
        }
        JSONArray hs = root.optJSONArray("highlights");
        if (hs != null) for (int i = 0; i < hs.length(); i++) {
            Highlight h = Highlight.fromJson(hs.getJSONObject(i));
            boolean exists = false;
            for (Highlight old : highlights) if (old.id.equals(h.id)) exists = true;
            if (!exists) highlights.add(h);
        }
        return restored;
    }
    private void webdavDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(10), dp(22), dp(10));
        box.addView(tv("Sincroniza progreso, marcadores y subrayados con tu servidor WebDAV (Nextcloud, ownCloud, etc.). La contraseña no se guarda.", 14, theme().text, false));
        EditText url = input();
        url.setHint("https://tu-servidor/remote.php/dav/files/usuario/tu-libro-flow.json");
        url.setText(prefs.getString("webdavUrl", ""));
        EditText user = input();
        user.setHint("Usuario");
        user.setText(prefs.getString("webdavUser", ""));
        EditText pass = input();
        pass.setHint("Contraseña (no se guarda)");
        pass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        box.addView(url, lpMatch()); box.addView(user, lpMatch()); box.addView(pass, lpMatch());
        dlg().setTitle("☁ WebDAV").setView(box)
                .setPositiveButton("⬆ Subir respaldo", (d, i) -> webdavSync(
                        url.getText().toString().trim(), user.getText().toString().trim(),
                        pass.getText().toString(), true))
                .setNeutralButton("⬇ Bajar respaldo", (d, i) -> webdavSync(
                        url.getText().toString().trim(), user.getText().toString().trim(),
                        pass.getText().toString(), false))
                .setNegativeButton("Cancelar", null).show();
    }
    private void webdavSync(String url, String user, String pass, boolean upload) {
        if (url.isEmpty()) { toast("Pon la URL WebDAV del archivo de respaldo"); return; }
        if (!user.isEmpty() && !UrlSafety.credentialsAllowed(url)) {
            toast("⚠ No mando tu usuario/contraseña por http:// fuera de tu red local. Usa https:// (o tu servidor en casa).");
            return;
        }
        prefs.edit().putString("webdavUrl", url).putString("webdavUser", user).apply();
        toast(upload ? "Subiendo respaldo a WebDAV…" : "Bajando respaldo de WebDAV…");
        new Thread(() -> {
            try {
                if (upload) {
                    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                    c.setRequestMethod("PUT");
                    c.setDoOutput(true);
                    c.setConnectTimeout(15000); c.setReadTimeout(30000);
                    c.setRequestProperty("Content-Type", "application/json");
                    if (!user.isEmpty()) c.setRequestProperty("Authorization", "Basic "
                            + android.util.Base64.encodeToString((user + ":" + pass).getBytes(StandardCharsets.UTF_8),
                            android.util.Base64.NO_WRAP));
                    try (OutputStream out = c.getOutputStream()) {
                        out.write(backupJson().getBytes(StandardCharsets.UTF_8));
                    }
                    int code = c.getResponseCode();
                    if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
                    handler.post(() -> toast("✓ Respaldo subido a WebDAV"));
                } else {
                    String json = httpGet(url, user, pass);
                    int restored = applyBackupJson(json);
                    handler.post(() -> { saveData(); showLibrary();
                        toast("✓ Respaldo WebDAV aplicado: progreso de " + restored + " libro(s)"); });
                }
            } catch (Exception e) {
                handler.post(() -> toast("WebDAV: " + e.getMessage()));
            }
        }).start();
    }


    // ---------- v1.1: colecciones, portada, subrayados, diccionario, respaldo completo ----------
    private void editCollectionTags(Book b) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(10), dp(22), dp(10));
        EditText col = input();
        col.setHint("Colección (ej. Novela, Manga, Derecho)");
        col.setText(b.collection);
        box.addView(col, lpMatch());
        EditText tg = input();
        tg.setHint("Etiquetas separadas por coma");
        tg.setText(b.tags);
        box.addView(tg, lpMatch());
        dlg().setTitle("📁 Colección y etiquetas").setView(box)
                .setPositiveButton("Guardar", (d, i) -> {
                    b.collection = col.getText().toString().trim();
                    b.tags = tg.getText().toString().trim();
                    saveData(); showLibrary();
                }).setNegativeButton("Cancelar", null).show();
    }

    private void pickCover(Book b) {
        coverTarget = b;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        startActivityForResult(i, REQ_COVER);
    }
    private void applyPickedCover(Uri uri) {
        new Thread(() -> {
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    byte[] buf = new byte[65536]; int n;
                    while ((n = in.read(buf)) > 0) { out.write(buf, 0, n); if (out.size() > 8*1024*1024) throw new Exception("imagen muy grande"); }
                }
                saveCover(coverTarget, out.toByteArray());
                handler.post(() -> { saveData(); showLibrary(); toast("✓ Portada actualizada"); });
            } catch (Exception e) {
                handler.post(() -> toast("No se pudo usar esa imagen: " + e.getMessage()));
            }
        }).start();
    }

    private String selectedText() {
        if (readerText == null) return "";
        int a = readerText.getSelectionStart(), b = readerText.getSelectionEnd();
        if (a < 0 || b <= a) return "";
        return readerText.getText().subSequence(a, b).toString().trim();
    }

    private void addHighlight() {
        String sel = selectedText();
        if (sel.isEmpty()) {
            toast("Selecciona primero un fragmento del texto (deja presionado) y luego toca 🖍");
            return;
        }
        String[] colors = {"Amarillo", "Verde", "Rosa", "Azul", "Naranja", "Morado"};
        String[] styles = {"Fondo", "Subrayado", "Tachado"};
        String[] cats = {"General", "Importante", "Duda", "Cita", "Estudio jurídico", "Tarea"};
        dlg().setTitle("🖍 Color").setItems(colors, (d, ci) ->
            dlg().setTitle("🖍 Estilo").setItems(styles, (d2, si) ->
                dlg().setTitle("🖍 Categoría").setItems(cats, (d3, ki) -> {
                    EditText note = input();
                    note.setHint("Nota (opcional)");
                    dlg()
                            .setTitle(colors[ci] + " · " + styles[si] + " · " + cats[ki])
                            .setMessage("«" + sel.substring(0, Math.min(160, sel.length())) + "…»")
                            .setView(note)
                            .setPositiveButton("Guardar", (d4, j) -> {
                                Highlight h = new Highlight();
                                h.bookId = current.id; h.unit = unit; h.text = sel;
                                h.note = note.getText().toString().trim();
                                h.color = colors[ci]; h.style = styles[si]; h.category = cats[ki];
                                highlights.add(h); saveData();
                                toast("✓ Subrayado guardado");
                            }).setNegativeButton("Cancelar", null).show();
                }).show()
            ).show()
        ).show();
    }

    private String highlightLabel(Highlight h) {
        return "🖍 " + h.category + " · " + h.color + "/" + h.style + " · Cap. " + (h.unit + 1)
                + ": «" + h.text.substring(0, Math.min(70, h.text.length())) + "…»"
                + (h.note.isEmpty() ? "" : " — " + h.note);
    }
    private void showHighlightList(List<Highlight> list, boolean canJump) {
        if (list.isEmpty()) { toast("Sin subrayados para mostrar"); return; }
        String[] items = new String[list.size()];
        for (int i = 0; i < list.size(); i++) items[i] = highlightLabel(list.get(i));
        dlg().setTitle("🖍 Subrayados (" + list.size() + ")")
                .setItems(items, (d, i) -> {
                    Highlight h = list.get(i);
                    DlgBuilder b = dlg()
                            .setTitle("🖍 " + h.category + " · " + h.color + "/" + h.style)
                            .setMessage("«" + h.text + "»" + (h.note.isEmpty() ? "" : "\n\nNota: " + h.note))
                            .setNegativeButton("Cerrar", null)
                            .setNeutralButton("Eliminar", (d2, j) -> {
                                highlights.remove(h); saveData(); toast("Subrayado eliminado");
                            });
                    if (canJump) b.setPositiveButton("Ir al capítulo", (d2, j) -> goToUnit(h.unit, 0));
                    b.show();
                }).show();
    }
    private void bookHighlights() {
        List<Highlight> mine = new ArrayList<>();
        for (Highlight h : highlights) if (h.bookId.equals(current.id)) mine.add(h);
        if (mine.isEmpty()) { toast("Este libro aún no tiene subrayados"); return; }
        showHighlightList(mine, true);
    }

    private String highlightsExport(String format) {
        StringBuilder sb = new StringBuilder();
        if (format.equals("html")) sb.append("<!doctype html><meta charset=\"utf-8\"><title>Mis subrayados</title><h1>Mis subrayados — Tu Libro Flow</h1>\n");
        else if (format.equals("md")) sb.append("# Mis subrayados — Tu Libro Flow\n\n");
        for (Highlight h : highlights) {
            String title = "Libro eliminado";
            for (Book b : books) if (b.id.equals(h.bookId)) title = b.title;
            if (format.equals("html")) {
                sb.append("<section><h2>").append(escHtml(title)).append(" · Cap. ").append(h.unit + 1)
                  .append(" · ").append(escHtml(h.category)).append("</h2><blockquote>")
                  .append(escHtml(h.text)).append("</blockquote>");
                if (!h.note.isEmpty()) sb.append("<p><b>Nota:</b> ").append(escHtml(h.note)).append("</p>");
                sb.append("</section>\n");
            } else if (format.equals("md")) {
                sb.append("## ").append(title).append(" · Cap. ").append(h.unit + 1)
                  .append(" · ").append(h.category).append(" · ").append(h.color).append("/").append(h.style)
                  .append("\n\n> ").append(h.text.replace("\n", "\n> ")).append("\n");
                if (!h.note.isEmpty()) sb.append("\n**Nota:** ").append(h.note).append("\n");
                sb.append("\n");
            } else {
                sb.append("📚 ").append(title).append(" · Cap. ").append(h.unit + 1)
                  .append(" · ").append(h.category).append(" · ").append(h.color).append("/").append(h.style)
                  .append("\n«").append(h.text).append("»");
                if (!h.note.isEmpty()) sb.append("\nNota: ").append(h.note);
                sb.append("\n\n");
            }
        }
        return sb.toString();
    }
    private String escHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
    private void shareHighlights(String format) {
        Intent in = new Intent(Intent.ACTION_SEND);
        in.setType(format.equals("html") ? "text/html" : "text/plain");
        in.putExtra(Intent.EXTRA_SUBJECT, "Mis subrayados — Tu Libro Flow");
        in.putExtra(Intent.EXTRA_TEXT, highlightsExport(format));
        startActivity(Intent.createChooser(in, "Exportar subrayados"));
    }
    private void allHighlights() {
        if (highlights.isEmpty()) { toast("Todavía no tienes subrayados"); return; }
        String[] opts = {"Ver todos", "🔍 Buscar en subrayados", "↗ Compartir texto",
                "↗ Exportar Markdown", "↗ Exportar HTML"};
        dlg().setTitle("🖍 Subrayados y notas (" + highlights.size() + ")")
                .setItems(opts, (d, i) -> {
                    if (i == 0) showHighlightList(new ArrayList<>(highlights), false);
                    else if (i == 1) {
                        EditText q = input();
                        q.setHint("Palabra, categoría, color o nota…");
                        dlg().setTitle("🔍 Buscar en subrayados").setView(q)
                                .setPositiveButton("Buscar", (d2, j) -> {
                                    String needle = q.getText().toString().trim().toLowerCase(Locale.ROOT);
                                    List<Highlight> found = new ArrayList<>();
                                    for (Highlight h : highlights) {
                                        String hay = (h.text + " " + h.note + " " + h.category + " " + h.color + " " + h.style)
                                                .toLowerCase(Locale.ROOT);
                                        if (needle.isEmpty() || hay.contains(needle)) found.add(h);
                                    }
                                    showHighlightList(found, false);
                                }).setNegativeButton("Cancelar", null).show();
                    }
                    else if (i == 2) shareHighlights("txt");
                    else if (i == 3) shareHighlights("md");
                    else shareHighlights("html");
                }).show();
    }

    private void dictionarySelection() {
        String sel = selectedText();
        if (sel.isEmpty()) { toast("Selecciona primero una palabra o frase"); return; }
        String word = sel.split("\\s+")[0].replaceAll("[^\\p{L}\\p{N}-]", "");
        String[] opts = {"📖 Buscar significado de «" + word + "»", "🌐 Traducir selección",
                "📝 Guardar en Mi vocabulario"};
        dlg().setTitle("Diccionario").setItems(opts, (d, i) -> {
            if (i == 2) { addVocabulary(word, sel); return; }
            try {
                String url = i == 0
                        ? "https://dle.rae.es/" + Uri.encode(word)
                        : "https://translate.google.com/?sl=auto&tl=es&text=" + Uri.encode(sel.substring(0, Math.min(500, sel.length()))) + "&op=translate";
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception e) { toast("No se pudo abrir el navegador"); }
        }).show();
    }

    private void customThemeDialog() {
        String[][] presets = {
            {"Crema y naranja", "#FFF7ED", "#FFFFFF", "#2B1608", "#EA580C"},
            {"Verde suave", "#EAF4E4", "#FFFFFF", "#1E3318", "#3F7A2E"},
            {"Azul papel", "#EAF1FB", "#FFFFFF", "#12263F", "#2563EB"},
            {"Rosa suave", "#FDF0F4", "#FFFFFF", "#3B1220", "#DB2777"},
            {"Negro y dorado", "#111111", "#1E1E1E", "#F7E7BC", "#D4AF37"},
            {"Morado noche", "#1D1430", "#2A1E45", "#EFE8FF", "#A78BFA"},
        };
        String[] names = new String[presets.length];
        for (int i = 0; i < presets.length; i++) names[i] = presets[i][0];
        dlg().setTitle("🎨 Tema personalizado").setItems(names, (d, i) -> {
            prefs.edit().putBoolean("customTheme", true)
                    .putInt("customBg", Color.parseColor(presets[i][1]))
                    .putInt("customSurface", Color.parseColor(presets[i][2]))
                    .putInt("customText", Color.parseColor(presets[i][3]))
                    .putInt("customAccent", Color.parseColor(presets[i][4])).apply();
            showLibrary();
        }).show();
    }

    private Book importZipBooks(Uri uri) throws Exception {
        Book last = null; int count = 0; long grandTotal = 0;
        try (InputStream in = getContentResolver().openInputStream(uri);
             ZipInputStream zin = new ZipInputStream(in)) {
            ZipEntry e;
            while ((e = zin.getNextEntry()) != null && count < 50) {
                if (e.isDirectory()) continue;
                String name = new File(e.getName()).getName();
                String lower = name.toLowerCase(Locale.ROOT);
                String format = null;
                if (lower.endsWith(".epub")) format = "EPUB";
                else if (lower.endsWith(".pdf")) format = "PDF";
                else if (lower.endsWith(".cbz")) format = "CBZ";
                else if (lower.endsWith(".cbr") || lower.endsWith(".rar")) format = "CBR";
                else if (lower.endsWith(".docx")) format = "DOCX";
                else if (lower.endsWith(".odt")) format = "ODT";
                else if (lower.endsWith(".rtf")) format = "RTF";
                else if (lower.endsWith(".mobi") || lower.endsWith(".azw")) format = "MOBI";
                else if (lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".fb2") || lower.endsWith(".html")) format = "TXT";
                if (format == null) continue;
                Book b = new Book();
                b.format = format;
                b.title = name.replaceAll("(?i)\\.(epub|pdf|txt|md|cbz|cbr|rar|docx|odt|rtf|mobi|azw|fb2|html)$", "").replace('_', ' ');
                b.fileName = b.id + "." + format.toLowerCase(Locale.ROOT);
                long total = 0;
                try (OutputStream out = new FileOutputStream(bookFile(b))) {
                    byte[] buf = new byte[65536]; int n;
                    while ((n = zin.read(buf)) > 0) {
                        out.write(buf, 0, n); total += n; grandTotal += n;
                        // Tope por libro y del ZIP entero: 50 libros de
                        // 300 MB llenarían el teléfono sin avisar.
                        if (total > 300L*1024*1024) throw new Exception("libro demasiado grande en el ZIP");
                        if (grandTotal > 1024L*1024*1024) throw new Exception("ZIP demasiado grande en total (más de 1 GB de libros)");
                    }
                } catch (Exception ex) {
                    // Sin archivo a medias huérfano ocupando espacio.
                    try { bookFile(b).delete(); } catch (Exception ignored) { }
                    throw ex;
                }
                b.size = total;
                try { extractMetadata(b); } catch (Exception ignored) { }
                books.add(0, b); last = b; count++;
            }
        }
        if (last == null) throw new Exception("el ZIP no traía libros compatibles");
        return last;
    }

    private void exportFullZip() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        i.putExtra(Intent.EXTRA_TITLE, "tu-libro-flow-respaldo-completo.zip");
        startActivityForResult(i, REQ_ZIP_EXPORT);
    }
    private void writeFullZip(Uri uri) {
        new Thread(() -> {
            try {
                saveData();
                try (OutputStream out = getContentResolver().openOutputStream(uri);
                     ZipOutputStream z = new ZipOutputStream(out)) {
                    for (String name : new String[]{"library.json", "bookmarks.json", "highlights.json"}) {
                        File f = new File(getFilesDir(), name);
                        if (f.exists()) addToZip(z, f, name);
                    }
                    java.util.HashSet<String> zipped = new java.util.HashSet<>();
                    for (Book b : books) {
                        File f = bookFile(b);
                        if (f.exists() && zipped.add(b.fileName)) addToZip(z, f, "books/" + b.fileName);
                    }
                    File[] bf = booksDir().listFiles();
                    if (bf != null) for (File f : bf) if (f.isFile() && zipped.add(f.getName())) addToZip(z, f, "books/" + f.getName());
                    File[] cf = coversDir().listFiles();
                    if (cf != null) for (File f : cf) if (f.isFile()) addToZip(z, f, "covers/" + f.getName());
                }
                handler.post(() -> toast("✓ Respaldo completo ZIP guardado (libros, portadas, progreso, marcadores y subrayados)"));
            } catch (Exception e) {
                handler.post(() -> toast("No se pudo guardar el ZIP: " + e.getMessage()));
            }
        }).start();
    }
    private void addToZip(ZipOutputStream z, File f, String name) throws Exception {
        z.putNextEntry(new ZipEntry(name));
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) z.write(buf, 0, n);
        }
        z.closeEntry();
    }
    private void importFullZipPick() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        startActivityForResult(i, REQ_ZIP_IMPORT);
    }
    private void readFullZip(Uri uri) {
        new Thread(() -> {
            try {
                int files = 0; long grandTotal = 0;
                try (InputStream in = getContentResolver().openInputStream(uri);
                     ZipInputStream zin = new ZipInputStream(in)) {
                    ZipEntry e;
                    while ((e = zin.getNextEntry()) != null) {
                        if (e.isDirectory()) continue;
                        String name = e.getName().replace('\\', '/');
                        File dest;
                        if (name.equals("library.json") || name.equals("bookmarks.json") || name.equals("highlights.json"))
                            dest = new File(getFilesDir(), name);
                        else if (name.startsWith("books/")) dest = new File(booksDir(), new File(name).getName());
                        else if (name.startsWith("covers/")) dest = new File(coversDir(), new File(name).getName());
                        else continue;
                        if (dest.getName().isEmpty() || dest.getName().equals(".")
                                || dest.getName().equals("..")) continue;
                        if (files >= 2000) throw new Exception("demasiados archivos en el ZIP");
                        // A .tmp y renombrar al terminar la entrada: si el
                        // ZIP falla a mitad, tu biblioteca/libros actuales
                        // quedan intactos (antes se sobrescribían directo
                        // y un fallo dejaba la biblioteca a medias).
                        File tmp = new File(dest.getParentFile(), dest.getName() + ".importando");
                        try {
                            try (OutputStream out = new FileOutputStream(tmp)) {
                                byte[] buf = new byte[65536]; int n; long total = 0;
                                while ((n = zin.read(buf)) > 0) {
                                    out.write(buf, 0, n); total += n; grandTotal += n;
                                    if (total > 500L*1024*1024) throw new Exception("archivo demasiado grande");
                                    if (grandTotal > 2L*1024*1024*1024) throw new Exception("ZIP demasiado grande en total (más de 2 GB)");
                                }
                            }
                            if (!tmp.renameTo(dest)) {
                                try (InputStream tin = new FileInputStream(tmp);
                                     OutputStream out = new FileOutputStream(dest)) {
                                    byte[] buf = new byte[65536]; int n;
                                    while ((n = tin.read(buf)) > 0) out.write(buf, 0, n);
                                }
                                tmp.delete();
                            }
                        } catch (Exception ex) {
                            try { tmp.delete(); } catch (Exception ignored) { }
                            throw ex;
                        }
                        files++;
                    }
                }
                final int ff = files;
                handler.post(() -> { loadData(); showLibrary(); toast("✓ Respaldo completo importado (" + ff + " archivos)"); });
            } catch (Exception e) {
                handler.post(() -> toast("No se pudo importar el ZIP: " + e.getMessage()));
            }
        }).start();
    }
}
