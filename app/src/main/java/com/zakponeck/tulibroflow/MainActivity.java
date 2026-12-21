package com.zakponeck.tulibroflow;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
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
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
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

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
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
        String tags = "";
        String sourcePath = "";

        JSONObject toJson() throws Exception {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("title", title); o.put("author", author);
            o.put("format", format); o.put("fileName", fileName); o.put("coverName", coverName);
            o.put("added", added); o.put("lastRead", lastRead); o.put("size", size);
            o.put("progress", progress); o.put("unit", unit); o.put("unitRatio", unitRatio);
            o.put("totalUnits", totalUnits); o.put("favorite", favorite);
            o.put("finished", finished); o.put("readingMillis", readingMillis);
            o.put("collection", collection); o.put("tags", tags); o.put("sourcePath", sourcePath);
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
            b.sourcePath = o.optString("sourcePath", "");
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
        String color = "Amarillo"; long time = System.currentTimeMillis();
        JSONObject toJson() throws Exception { JSONObject o=new JSONObject();
            o.put("id",id);o.put("bookId",bookId);o.put("unit",unit);o.put("text",text);
            o.put("note",note);o.put("color",color);o.put("time",time); return o; }
        static Highlight fromJson(JSONObject o){ Highlight h=new Highlight();
            h.id=o.optString("id",h.id);h.bookId=o.optString("bookId","");h.unit=o.optInt("unit",0);
            h.text=o.optString("text","");h.note=o.optString("note","");h.color=o.optString("color","Amarillo");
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
    };

    private SharedPreferences prefs;
    private final List<Book> books = new ArrayList<>();
    private final List<Bookmark> bookmarks = new ArrayList<>();
    private final List<Highlight> highlights = new ArrayList<>();
    private Book coverTarget;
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

    private Theme theme() {
        if (prefs.getBoolean("customTheme", false)) {
            return new Theme("Personalizado", prefs.getInt("customBg", 0xFFFFF7ED),
                prefs.getInt("customSurface", 0xFFFFFFFF), prefs.getInt("customText", 0xFF2B1608),
                prefs.getInt("customText", 0xFF2B1608), prefs.getInt("customAccent", 0xFFEA580C), 0xFFFFFFFF);
        }
        if (prefs.getBoolean("autoNight", false)) {
            int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            if (h >= 19 || h < 7) return THEMES[3];
        }
        int i = prefs.getInt("theme", 0);
        if (i < 0 || i >= THEMES.length) i = 0;
        return THEMES[i];
    }
    private void applyBrightness() {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        int b = prefs.getInt("brightness", 0);
        lp.screenBrightness = b <= 0 ? -1f : Math.max(0.05f, Math.min(1f, b / 100f));
        getWindow().setAttributes(lp);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (current != null && prefs.getBoolean("volumeKeys", false)
                && e.getAction() == KeyEvent.ACTION_DOWN) {
            if (e.getKeyCode() == KeyEvent.KEYCODE_VOLUME_DOWN) { stepUnit(rtl && isPageFormat(current) ? -1 : 1); return true; }
            if (e.getKeyCode() == KeyEvent.KEYCODE_VOLUME_UP) { stepUnit(rtl && isPageFormat(current) ? 1 : -1); return true; }
        }
        return super.dispatchKeyEvent(e);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("tulibroflow", MODE_PRIVATE);
        gridMode = prefs.getBoolean("grid", false);
        sortMode = prefs.getInt("sort", 0);
        loadData();
        initTts();
        showLibrary();
        if (prefs.getBoolean("autoScan", true)) handler.postDelayed(() -> scanLibrary(false), 600);
        Intent in = getIntent();
        if (in != null && Intent.ACTION_VIEW.equals(in.getAction()) && in.getData() != null) {
            importUris(Collections.singletonList(in.getData()), true);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (scanAfterPermission && hasScanAccess()) {
            scanAfterPermission = false;
            handler.postDelayed(() -> scanLibrary(true), 400);
        }
    }

    @Override protected void onPause() {
        super.onPause();
        saveReaderPosition();
        saveData();
    }

    @Override protected void onDestroy() {
        stopAutoScroll();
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
        try {
            File f = new File(getFilesDir(), "library.json");
            if (f.exists()) {
                JSONArray a = new JSONArray(readTextFile(f));
                for (int i = 0; i < a.length(); i++) books.add(Book.fromJson(a.getJSONObject(i)));
            }
            File hf = new File(getFilesDir(), "highlights.json");
            if (hf.exists()) {
                JSONArray a = new JSONArray(readTextFile(hf));
                for (int i = 0; i < a.length(); i++) highlights.add(Highlight.fromJson(a.getJSONObject(i)));
            }
            File m = new File(getFilesDir(), "bookmarks.json");
            if (m.exists()) {
                JSONArray a = new JSONArray(readTextFile(m));
                for (int i = 0; i < a.length(); i++) bookmarks.add(Bookmark.fromJson(a.getJSONObject(i)));
            }
        } catch (Exception ignored) { }
    }

    private void saveData() {
        try {
            JSONArray a = new JSONArray();
            for (Book b : books) a.put(b.toJson());
            writeTextFile(new File(getFilesDir(), "library.json"), a.toString());
            JSONArray m = new JSONArray();
            for (Bookmark b : bookmarks) m.put(b.toJson());
            writeTextFile(new File(getFilesDir(), "bookmarks.json"), m.toString());
            JSONArray ha = new JSONArray();
            for (Highlight h : highlights) ha.put(h.toJson());
            writeTextFile(new File(getFilesDir(), "highlights.json"), ha.toString());
            Book cont = null;
            for (Book b : books) if (b.lastRead > 0 && !b.finished && (cont == null || b.lastRead > cont.lastRead)) cont = b;
            prefs.edit().putString("widgetTitle", cont == null ? "Toca para abrir tu biblioteca" : cont.title)
                .putInt("widgetProgress", cont == null ? 0 : (int) Math.round(cont.progress * 100)).apply();
            try { ContinueWidget.updateAll(this); } catch (Exception ignored) { }
        } catch (Exception ignored) { }
    }

    private String readTextFile(File f) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
        return out.toString("UTF-8");
    }
    private void writeTextFile(File f, String s) throws Exception {
        try (OutputStream out = new FileOutputStream(f)) { out.write(s.getBytes(StandardCharsets.UTF_8)); }
    }

    // ---------- Utilidades UI ----------
    private int dp(int v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private TextView tv(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button btn(String s, int bg, int fg) {
        Button b = new Button(this);
        b.setText(s); b.setTextColor(fg); b.setAllCaps(false);
        b.setBackground(rounded(bg, 12));
        b.setPadding(dp(12), dp(8), dp(12), dp(8));
        b.setMinHeight(dp(44));
        return b;
    }

    private LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    private LinearLayout.LayoutParams lpWrap() { return lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT); }
    private LinearLayout.LayoutParams lpMatch() { return lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT); }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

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
                l = bars.left; t = bars.top; r = bars.right; b = bars.bottom;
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
        getWindow().setStatusBarColor(t.accent);
        getWindow().setNavigationBarColor(t.bg);
        if (prefs.getBoolean("keepScreen", false))
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    // ---------- Biblioteca ----------
    private void showLibrary() {
        current = null;
        Theme t = theme();
        applyWindow(t);
        applyBrightness();
        exitFullscreen();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(t.bg);
        root.setPadding(dp(16), dp(14), dp(16), dp(10));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(tv("📚 Tu Libro Flow", 27, t.text, true));
        int favCount = 0, readingCount = 0;
        for (Book bk : books) { if (bk.favorite) favCount++; if (bk.lastRead > 0 && !bk.finished) readingCount++; }
        titles.addView(tv(books.size() + " libros · " + readingCount + " en lectura · ★ " + favCount
                + (prefs.getBoolean("autoScan", true) ? " · escaneo automático" : ""), 13, t.muted, false));
        head.addView(titles, lp(0, LinearLayout.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) titles.getLayoutParams()).weight = 1;
        Button menu = btn("⋮", t.surface, t.text);
        menu.setOnClickListener(v -> libraryMenu(v));
        head.addView(menu, lpWrap());
        root.addView(head, lpMatch());

        // Continuar leyendo
        Book cont = null;
        for (Book b : books) if (b.lastRead > 0 && !b.finished && (cont == null || b.lastRead > cont.lastRead)) cont = b;
        if (cont != null) {
            final Book cb = cont;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(rounded(t.accent, 16));
            card.setPadding(dp(16), dp(12), dp(16), dp(12));
            card.addView(tv("▶ Continuar leyendo", 13, t.onAccent, true));
            card.addView(tv(cb.title, 18, t.onAccent, true));
            card.addView(tv(cb.format + " · " + Math.round(cb.progress * 100) + "% leído", 13, t.onAccent, false));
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

        EditText search = new EditText(this);
        search.setHint("Buscar por título o autor…");
        search.setText(query);
        search.setTextColor(t.text); search.setHintTextColor(t.muted);
        search.setBackground(rounded(t.surface, 12));
        search.setPadding(dp(14), dp(10), dp(14), dp(10));
        search.setSingleLine(true);
        LinearLayout.LayoutParams sp = lpMatch(); sp.topMargin = dp(12);
        root.addView(search, sp);

        HorizontalScrollView chipsScroll = new HorizontalScrollView(this);
        chipsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        java.util.LinkedHashSet<String> fset = new java.util.LinkedHashSet<>(java.util.Arrays.asList("Todos", "★ Favoritos", "EPUB", "PDF", "TXT", "CBZ", "Terminados"));
        for (Book bk : books) if (!bk.collection.isEmpty()) fset.add("📁 " + bk.collection);
        String[] filters = fset.toArray(new String[0]);
        for (String f : filters) {
            boolean sel = filter.equals(f);
            Button c = btn(f, sel ? t.accent : t.surface, sel ? t.onAccent : t.text);
            c.setOnClickListener(v -> { filter = f; showLibrary(); });
            LinearLayout.LayoutParams cpl = lpWrap(); cpl.rightMargin = dp(8); cpl.topMargin = dp(10);
            chips.addView(c, cpl);
        }
        chipsScroll.addView(chips);
        root.addView(chipsScroll, lpMatch());

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button imp = btn("＋ Importar libros", t.accent, t.onAccent);
        imp.setOnClickListener(v -> pickBooks());
        actions.addView(imp, lp(0, LinearLayout.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) imp.getLayoutParams()).weight = 1;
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
        LinearLayout.LayoutParams ap = lpMatch(); ap.topMargin = dp(10);
        root.addView(actions, ap);

        ScrollView scroll = new ScrollView(this);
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
                fillBookList(list, t);
            }
            public void afterTextChanged(Editable s) { }
        });
        fillBookList(list, t);
        applySystemInsets(root);
        setContentView(root);
    }

    private List<Book> visibleBooks() {
        List<Book> out = new ArrayList<>();
        String q = query.trim().toLowerCase(Locale.ROOT);
        for (Book b : books) {
            if (filter.equals("★ Favoritos") && !b.favorite) continue;
            if (filter.equals("Terminados") && !b.finished) continue;
            if ((filter.equals("EPUB") || filter.equals("PDF") || filter.equals("TXT") || filter.equals("CBZ"))
                    && !b.format.equals(filter)) continue;
            if (filter.startsWith("📁 ") && !b.collection.equals(filter.substring(3))) continue;
            if (!q.isEmpty() && !(b.title.toLowerCase(Locale.ROOT).contains(q)
                    || b.author.toLowerCase(Locale.ROOT).contains(q)
                    || b.collection.toLowerCase(Locale.ROOT).contains(q)
                    || b.tags.toLowerCase(Locale.ROOT).contains(q))) continue;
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

    private void fillBookList(LinearLayout list, Theme t) {
        list.removeAllViews();
        List<Book> vis = visibleBooks();
        if (vis.isEmpty()) {
            TextView empty = tv(books.isEmpty()
                    ? "Tu biblioteca está vacía.\n\nToca «🔎 Escanear» para buscar EPUB, PDF, TXT y CBZ en tu teléfono, o «＋ Importar libros» para elegirlos manualmente."
                    : "Ningún libro coincide con el filtro o la búsqueda.", 16, t.muted, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(40), dp(20), dp(20));
            list.addView(empty, lpMatch());
            if (books.isEmpty()) {
                Button sample = btn("Crear libro de ejemplo", t.surface, t.text);
                sample.setOnClickListener(v -> createSampleBook());
                list.addView(sample, lpMatch());
            }
            return;
        }
        int style = prefs.getInt("libraryStyle", 0);
        if (style == 0 && query.trim().isEmpty() && filter.equals("Todos")) {
            addShelf(list, t, "▶ Seguir leyendo", shelfBooks(0));
            addShelf(list, t, "★ Favoritos", shelfBooks(1));
            addShelf(list, t, "🆕 Recientes", shelfBooks(2));
            java.util.LinkedHashSet<String> cols = new java.util.LinkedHashSet<>();
            for (Book b : books) if (!b.collection.isEmpty()) cols.add(b.collection);
            for (String c : cols) {
                List<Book> inCol = new ArrayList<>();
                for (Book b : vis) if (b.collection.equals(c)) inCol.add(b);
                addShelf(list, t, "📁 " + c, inCol);
            }
            list.addView(tv("📚 Todos tus libros", 19, t.text, true));
            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(Math.max(2, Math.min(4, prefs.getInt("gridCols", 3))));
            for (Book b : vis) grid.addView(bookGridCell(b, t));
            list.addView(grid, lpMatch());
        } else if (style == 1) {
            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(Math.max(2, Math.min(4, prefs.getInt("gridCols", 3))));
            for (Book b : vis) grid.addView(bookGridCell(b, t));
            list.addView(grid, lpMatch());
        } else if (style == 3) {
            for (Book b : vis) list.addView(bookCompactRow(b, t));
        } else {
            for (Book b : vis) list.addView(bookRow(b, t));
        }
    }

    private View coverView(Book b, Theme t, int wDp, int hDp) {
        FrameLayout frame = new FrameLayout(this);
        frame.setLayoutParams(lp(dp(wDp), dp(hDp)));
        Bitmap bmp = null;
        if (b.coverName != null && !b.coverName.isEmpty()) {
            File cf = new File(coversDir(), b.coverName);
            if (cf.exists()) bmp = decodeSampled(cf, dp(wDp) * 2, dp(hDp) * 2);
        }
        if (bmp != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackground(rounded(t.surface, 10));
            frame.addView(iv, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        } else {
            int[] palette = {0xFFEA580C, 0xFF7C3AED, 0xFF0E7490, 0xFFB91C1C, 0xFF15803D, 0xFFB45309};
            int color = palette[Math.abs(b.title.hashCode()) % palette.length];
            TextView ph = tv((b.title.isEmpty() ? "📖" : b.title.substring(0, 1).toUpperCase(Locale.ROOT))
                    + "\n" + (b.author.isEmpty() ? b.format : b.author), 30, Color.WHITE, true);
            ph.setGravity(Gravity.CENTER);
            ph.setPadding(dp(6), dp(6), dp(6), dp(6));
            GradientDrawable grad = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[]{color, 0xFF1F2937});
            grad.setCornerRadius(dp(10));
            ph.setBackground(grad);
            frame.addView(ph, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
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

    private View bookRow(Book b, Theme t) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackground(rounded(t.surface, 16));
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        row.addView(coverView(b, t, 62, 88));
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(14), 0, 0, 0);
        TextView title = tv((b.favorite ? "★ " : "") + b.title, 17, t.text, true);
        title.setMaxLines(2);
        info.addView(title);
        if (prefs.getBoolean("showAuthor", true) && !b.author.isEmpty()) info.addView(tv(b.author, 14, t.muted, false));
        String meta = b.format + " · " + humanSize(b.size)
                + (b.totalUnits > 0 ? " · " + b.totalUnits + (isPageFormat(b) ? " páginas" : " capítulos") : "");
        info.addView(tv(meta, 13, t.muted, false));
        if (!b.collection.isEmpty() || !b.tags.isEmpty())
            info.addView(tv((b.collection.isEmpty() ? "" : "📁 " + b.collection + "  ") + (b.tags.isEmpty() ? "" : "🏷 " + b.tags), 12, t.muted, false));
        if (prefs.getBoolean("showProgress", true))
            info.addView(tv(b.finished ? "✓ Terminado" : Math.round(b.progress * 100) + "% leído", 13, t.accent, true));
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
        int cols = Math.max(2, Math.min(4, prefs.getInt("gridCols", 3)));
        int w = (getResources().getDisplayMetrics().widthPixels - dp(32)) / cols - dp(12);
        cell.addView(coverView(b, t, w / Math.max(1, dp(1)), (int) (w * 1.42f) / Math.max(1, dp(1))));
        TextView title = tv((b.favorite ? "★ " : "") + b.title, 13, t.text, true);
        title.setMaxLines(2); title.setGravity(Gravity.CENTER);
        cell.addView(title);
        if (prefs.getBoolean("showProgress", true)) cell.addView(tv(Math.round(b.progress * 100) + "%", 12, t.accent, true));
        cell.setOnClickListener(v -> openBook(b));
        cell.setOnLongClickListener(v -> { bookMenu(b); return true; });
        GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
        gp.width = (getResources().getDisplayMetrics().widthPixels - dp(32)) / cols;
        gp.height = GridLayout.LayoutParams.WRAP_CONTENT;
        cell.setLayoutParams(gp);
        return cell;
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
        for (Book b : shelf) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setBackground(rounded(t.surface, 14));
            cell.setPadding(dp(8), dp(8), dp(8), dp(8));
            cell.addView(coverView(b, t, coverW, (int) (coverW * 1.42f)));
            TextView tt = tv(b.title, 13, t.text, true);
            tt.setMaxLines(2); tt.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tp = lp(dp(coverW + 8), LinearLayout.LayoutParams.WRAP_CONTENT);
            tp.topMargin = dp(6);
            cell.addView(tt, tp);
            if (prefs.getBoolean("showAuthor", true) && !b.author.isEmpty()) {
                TextView au = tv(b.author, 11, t.muted, false);
                au.setMaxLines(1); au.setGravity(Gravity.CENTER);
                cell.addView(au, lp(dp(coverW + 8), LinearLayout.LayoutParams.WRAP_CONTENT));
            }
            if (prefs.getBoolean("showProgress", true))
                cell.addView(tv(b.finished ? "✓ Terminado" : Math.round(b.progress * 100) + "%", 12, t.accent, true));
            cell.setOnClickListener(v -> openBook(b));
            cell.setOnLongClickListener(v -> { bookMenu(b); return true; });
            LinearLayout.LayoutParams cp = lpWrap(); cp.rightMargin = dp(10);
            row.addView(cell, cp);
        }
        hs.addView(row);
        list.addView(hs, lpMatch());
        View shelfBar = new View(this);
        GradientDrawable wood = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{t.accent, 0xFF7C4A21, t.accent});
        wood.setCornerRadius(dp(4));
        shelfBar.setBackground(wood);
        LinearLayout.LayoutParams bp = lpMatch(); bp.height = dp(7); bp.bottomMargin = dp(16);
        list.addView(shelfBar, bp);
    }

    private View bookCompactRow(Book b, Theme t) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(rounded(t.surface, 12));
        row.setPadding(dp(8), dp(7), dp(10), dp(7));
        row.addView(coverView(b, t, 38, 54));
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(10), 0, 0, 0);
        TextView title = tv((b.favorite ? "★ " : "") + b.title, 15, t.text, true);
        title.setMaxLines(1);
        info.addView(title);
        String meta = (prefs.getBoolean("showAuthor", true) && !b.author.isEmpty() ? b.author + " · " : "")
                + b.format + (prefs.getBoolean("showProgress", true) ? " · " + Math.round(b.progress * 100) + "%" : "");
        info.addView(tv(meta, 12, t.muted, false));
        row.addView(info, lp(0, LinearLayout.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) info.getLayoutParams()).weight = 1;
        row.setOnClickListener(v -> openBook(b));
        row.setOnLongClickListener(v -> { bookMenu(b); return true; });
        LinearLayout.LayoutParams rp = lpMatch(); rp.bottomMargin = dp(7);
        row.setLayoutParams(rp);
        return row;
    }

    private boolean isPageFormat(Book b) { return b.format.equals("PDF") || b.format.equals("CBZ"); }

    private String humanSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.ROOT, "%.0f KB", bytes / 1024.0);
        return String.format(Locale.ROOT, "%.1f MB", bytes / 1048576.0);
    }

    private void bookMenu(Book b) {
        String[] opts = {"Abrir", b.favorite ? "Quitar de favoritos" : "★ Agregar a favoritos",
                b.finished ? "Marcar como no terminado" : "✓ Marcar terminado",
                "📁 Colección y etiquetas", "🖼 Cambiar portada",
                "Reiniciar progreso", "Información", "Eliminar de la biblioteca"};
        new AlertDialog.Builder(this).setTitle(b.title).setItems(opts, (d, i) -> {
            switch (i) {
                case 0: openBook(b); break;
                case 1: b.favorite = !b.favorite; saveData(); showLibrary(); break;
                case 2: b.finished = !b.finished; if (b.finished) b.progress = 1; saveData(); showLibrary(); break;
                case 3: editCollectionTags(b); break;
                case 4: pickCover(b); break;
                case 5: b.progress = 0; b.unit = 0; b.unitRatio = 0; b.finished = false; saveData(); showLibrary(); break;
                case 6: bookInfo(b); break;
                case 7: confirmDelete(b); break;
            }
        }).show();
    }

    private void bookInfo(Book b) {
        SimpleDateFormat df = new SimpleDateFormat("d MMM yyyy HH:mm", new Locale("es", "MX"));
        String msg = "Título: " + b.title
                + "\nAutor: " + (b.author.isEmpty() ? "—" : b.author)
                + "\nFormato: " + b.format
                + "\nTamaño: " + humanSize(b.size)
                + (b.totalUnits > 0 ? "\n" + (isPageFormat(b) ? "Páginas" : "Capítulos") + ": " + b.totalUnits : "")
                + "\nProgreso: " + Math.round(b.progress * 100) + "%"
                + "\nTiempo de lectura: " + humanTime(b.readingMillis)
                + "\nAgregado: " + df.format(new Date(b.added))
                + (b.lastRead > 0 ? "\nÚltima lectura: " + df.format(new Date(b.lastRead)) : "");
        new AlertDialog.Builder(this).setTitle("Información").setMessage(msg)
                .setPositiveButton("Cerrar", null).show();
    }

    private String humanTime(long ms) {
        long min = ms / 60000;
        if (min < 1) return "menos de 1 min";
        if (min < 60) return min + " min";
        return (min / 60) + " h " + (min % 60) + " min";
    }

    private void confirmDelete(Book b) {
        new AlertDialog.Builder(this).setTitle("Eliminar libro")
                .setMessage("¿Eliminar «" + b.title + "» de la biblioteca? Se borra la copia guardada en la app y sus marcadores. El archivo original de tu teléfono no se toca.")
                .setPositiveButton("Eliminar", (d, i) -> {
                    if (b.sourcePath == null || b.sourcePath.isEmpty()) bookFile(b).delete();
                    if (!b.coverName.isEmpty()) new File(coversDir(), b.coverName).delete();
                    bookmarks.removeIf(m -> m.bookId.equals(b.id));
                    highlights.removeIf(h -> h.bookId.equals(b.id));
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
        if (current == null) showLibrary();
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
                    String title = f.getName().replaceAll("(?i)\\.(epub|pdf|txt|md|cbz|fb2|html|htm)$", "")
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
                if (current == null) showLibrary();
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
                        String title = name.replaceAll("(?i)\\.(epub|pdf|txt|md|cbz|fb2|html|htm)$", "")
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

        new AlertDialog.Builder(this).setTitle("⚙ Biblioteca y escaneo").setView(sv)
                .setPositiveButton("Listo", (d, i) -> showLibrary()).show();
    }

    private LinearLayout.LayoutParams optionLp() {
        LinearLayout.LayoutParams p = lpMatch(); p.topMargin = dp(10); return p;
    }
    private void addOptionCheck(LinearLayout box, Theme t, String label, String key, boolean def) {
        CheckBox c = new CheckBox(this);
        c.setText(label); c.setTextColor(t.text);
        c.setChecked(prefs.getBoolean(key, def));
        c.setOnCheckedChangeListener((v, checked) -> prefs.edit().putBoolean(key, checked).apply());
        box.addView(c, lpMatch());
    }

    private void libraryMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add("🔎 Escanear libros ahora");
        pm.getMenu().add("⚙ Biblioteca y escaneo");
        pm.getMenu().add("🎨 Tema: " + theme().name);
        pm.getMenu().add("↕ Ordenar biblioteca");
        pm.getMenu().add("📊 Estadísticas");
        pm.getMenu().add("🔖 Todos los marcadores");
        pm.getMenu().add("💾 Exportar respaldo (progreso y marcadores)");
        pm.getMenu().add("📥 Importar respaldo");
        pm.getMenu().add("🗜 Respaldo completo ZIP (con libros)");
        pm.getMenu().add("📦 Importar respaldo completo ZIP");
        pm.getMenu().add("🖍 Subrayados y notas");
        pm.getMenu().add("🎨 Tema personalizado");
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
            else about();
            return true;
        });
        pm.show();
    }

    private void pickTheme(Runnable after) {
        String[] names = new String[THEMES.length];
        for (int i = 0; i < THEMES.length; i++)
            names[i] = (i == prefs.getInt("theme", 0) ? "✓ " : "") + THEMES[i].name;
        new AlertDialog.Builder(this).setTitle("Tema de lectura").setItems(names, (d, i) -> {
            prefs.edit().putInt("theme", i).putBoolean("customTheme", false).apply();
            after.run();
        }).show();
    }

    private void pickSort() {
        String[] opts = {"Recientes primero", "Título A-Z", "Autor A-Z", "Mayor progreso", "Mayor tamaño", "Fecha agregado"};
        new AlertDialog.Builder(this).setTitle("Ordenar por").setItems(opts, (d, i) -> {
            sortMode = i;
            prefs.edit().putInt("sort", i).apply();
            showLibrary();
        }).show();
    }

    private void showStats() {
        int epub = 0, pdf = 0, txt = 0, cbz = 0, fav = 0, fin = 0;
        long time = 0, size = 0;
        for (Book b : books) {
            switch (b.format) { case "EPUB": epub++; break; case "PDF": pdf++; break;
                case "CBZ": cbz++; break; default: txt++; }
            if (b.favorite) fav++;
            if (b.finished) fin++;
            time += b.readingMillis; size += b.size;
        }
        String msg = "Libros: " + books.size() + "  (EPUB " + epub + " · PDF " + pdf + " · TXT " + txt + " · CBZ " + cbz + ")"
                + "\nFavoritos: " + fav + " · Terminados: " + fin
                + "\nMarcadores: " + bookmarks.size()
                + "\nTiempo total de lectura: " + humanTime(time)
                + "\nSubrayados: " + highlights.size()
                + "\nDías de lectura registrados: " + prefs.getStringSet("readingDays", new HashSet<>()).size()
                + " · Meta diaria: " + prefs.getInt("dailyGoalMin", 20) + " min"
                + "\nEspacio usado por libros: " + humanSize(size);
        new AlertDialog.Builder(this).setTitle("📊 Estadísticas").setMessage(msg)
                .setPositiveButton("Cerrar", null).show();
    }

    private void about() {
        new AlertDialog.Builder(this).setTitle("Tu Libro Flow v1.2.0")
                .setMessage("Lector propio de Brandon Alberto Mendoza Morales (zakponeck).\n\n"
                        + "Lee EPUB, PDF, TXT y CBZ sin conexión, con biblioteca, portadas, temas, "
                        + "marcadores, búsqueda dentro del libro y lectura en voz alta.\n\n"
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
                "application/x-cbz", "application/vnd.comicbook+zip", "application/zip", "application/x-fictionbook+xml", "text/html", "text/markdown"});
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
                saveData();
                if (openAfter && lastF != null && okF == 1) openBook(lastF);
                else {
                    showLibrary();
                    toast(okF > 0 ? "✓ " + okF + " libro(s) agregados a tu biblioteca" : "No se pudo importar");
                    if (!err.isEmpty())
                        new AlertDialog.Builder(this).setTitle("Algunos no se pudieron importar")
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
else if (lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".fb2") || lower.endsWith(".html") || lower.endsWith(".htm")) format = "TXT";
        else if (lower.endsWith(".zip")) return importZipBooks(uri);
        else {
            String mime = getContentResolver().getType(uri);
            if ("application/pdf".equals(mime)) format = "PDF";
            else if ("application/epub+zip".equals(mime)) format = "EPUB";
            else if (mime != null && mime.startsWith("text/")) format = "TXT";
            else throw new Exception("formato no soportado (usa EPUB, PDF, TXT, CBZ, FB2, HTML o ZIP con libros)");
        }
        Book b = new Book();
        b.format = format;
        b.title = name.replaceAll("(?i)\\.(epub|pdf|txt|md|cbz|fb2|html|htm)$", "").replace('_', ' ');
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
            case "CBZ": {
                List<String> imgs = cbzImages(f);
                b.totalUnits = imgs.size();
                if (!imgs.isEmpty()) {
                    byte[] bytes = readZipEntry(f, imgs.get(0), 8 * 1024 * 1024);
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
            while (o.outWidth / (sample * 2) >= 480) sample *= 2;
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
        byte[] coverBytes = null;
    }

    private byte[] readZipEntry(File zip, String entry, int maxBytes) {
        try (ZipFile zf = new ZipFile(zip)) {
            ZipEntry e = zf.getEntry(entry);
            if (e == null) return null;
            try (InputStream in = zf.getInputStream(e)) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[65536]; int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > maxBytes) break;
                }
                return out.toByteArray();
            }
        } catch (Exception e) { return null; }
    }

    private String zipText(ZipFile zf, String entry) {
        try {
            ZipEntry e = zf.getEntry(entry);
            if (e == null) return null;
            try (InputStream in = zf.getInputStream(e)) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[65536]; int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    if (out.size() > 4 * 1024 * 1024) break;
                }
                return out.toString("UTF-8");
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
                        ByteArrayOutputStream out = new ByteArrayOutputStream();
                        byte[] buf = new byte[65536]; int n;
                        while ((n = in.read(buf)) > 0 && out.size() < 8 * 1024 * 1024) out.write(buf, 0, n);
                        p.coverBytes = out.toByteArray();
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
        return String.join("/", parts);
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

    private String decodeEntities(String s) {
        s = s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<")
                .replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'")
                .replace("&mdash;", "—").replace("&ndash;", "–").replace("&hellip;", "…")
                .replace("&laquo;", "«").replace("&raquo;", "»");
        Matcher m = Pattern.compile("&#(\\d+);").matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            int code;
            try { code = Integer.parseInt(m.group(1)); } catch (Exception e) { code = 32; }
            m.appendReplacement(sb, Matcher.quoteReplacement(String.valueOf((char) code)));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private List<String[]> parseTxt(File f) throws Exception {
        byte[] bytes;
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > 32 * 1024 * 1024) break;
            }
            bytes = out.toByteArray();
        }
        String text;
        try {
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
        File f = bookFile(b);
        if (!f.exists()) { toast("El archivo de este libro ya no está en la app"); return; }
        toast("Abriendo «" + b.title + "»…");
        new Thread(() -> {
            try {
                List<String> titles = new ArrayList<>(), texts = new ArrayList<>();
                List<String> imgs = new ArrayList<>();
                int total;
                switch (b.format) {
                    case "EPUB": {
                        ParsedEpub p = parseEpub(f, true);
                        titles = p.chapterTitles; texts = p.chapterTexts;
                        total = texts.size();
                        break;
                    }
                    case "CBZ": imgs = cbzImages(f); total = imgs.size(); break;
                    case "PDF": total = -1; break; // se abre en hilo principal
                    default: {
                        for (String[] ch : parseTxt(f)) { titles.add(ch[0]); texts.add(ch[1]); }
                        total = texts.size();
                    }
                }
                final List<String> titlesF = titles, textsF = texts, imgsF = imgs;
                final int totalF = total;
                handler.post(() -> {
                    current = b;
                    chapterTitles = titlesF; chapterTexts = textsF; cbzEntries = imgsF;
                    if (b.format.equals("PDF")) {
                        try {
                            closePdf();
                            pdfFd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
                            pdf = new PdfRenderer(pdfFd);
                            b.totalUnits = pdf.getPageCount();
                        } catch (Exception e) {
                            toast("No se pudo abrir el PDF: " + e.getMessage());
                            current = null;
                            return;
                        }
                    } else {
                        b.totalUnits = totalF;
                    }
                    unit = Math.max(0, Math.min(b.unit, Math.max(0, b.totalUnits - 1)));
                    b.lastRead = System.currentTimeMillis();
                    readerStart = System.currentTimeMillis();
                    rtl = prefs.getBoolean("rtl_" + b.id, false);
                    saveData();
                    showReader();
                });
            } catch (Exception e) {
                handler.post(() -> toast("No se pudo abrir: " + e.getMessage()));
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
            current.readingMillis += System.currentTimeMillis() - readerStart;
            java.util.Set<String> days = new HashSet<>(prefs.getStringSet("readingDays", new HashSet<>()));
            days.add(new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date()));
            prefs.edit().putStringSet("readingDays", days).apply();
        }
        readerStart = 0;
        stopAutoScroll();
        if (tts != null) tts.stop();
        closePdf();
        saveData();
        showLibrary();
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
        root.setBackgroundColor(t.bg);

        // Barra superior
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(t.surface);
        top.setPadding(dp(8), dp(6), dp(8), dp(6));
        Button back = btn("←", t.surface, t.text);
        back.setOnClickListener(v -> exitReader());
        top.addView(back, lpWrap());
        readerTitle = tv(current.title, 15, t.text, true);
        readerTitle.setMaxLines(1);
        readerTitle.setPadding(dp(8), 0, dp(8), 0);
        top.addView(readerTitle, lp(0, LinearLayout.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) readerTitle.getLayoutParams()).weight = 1;
        Button fav = btn(current.favorite ? "★" : "☆", t.surface, t.accent);
        fav.setOnClickListener(v -> {
            current.favorite = !current.favorite;
            fav.setText(current.favorite ? "★" : "☆");
            saveData();
        });
        top.addView(fav, lpWrap());
        Button more = btn("⋮", t.surface, t.text);
        more.setOnClickListener(v -> readerMenu(v));
        top.addView(more, lpWrap());
        root.addView(top, lpMatch());

        // Contenido
        if (isPageFormat(current)) {
            pageImage = new TouchImageView(this);
            pageImage.setBackgroundColor(t.bg);
            root.addView(pageImage, lp(LinearLayout.LayoutParams.MATCH_PARENT, 0));
            ((LinearLayout.LayoutParams) pageImage.getLayoutParams()).weight = 1;
            readerScroll = null; readerText = null;
        } else {
            readerScroll = new ScrollView(this);
            readerText = new TextView(this);
            int margin = prefs.getInt("margin", 22);
            readerText.setPadding(dp(margin), dp(18), dp(margin), dp(60));
            readerText.setTextIsSelectable(true);
            readerScroll.addView(readerText);
            root.addView(readerScroll, lp(LinearLayout.LayoutParams.MATCH_PARENT, 0));
            ((LinearLayout.LayoutParams) readerScroll.getLayoutParams()).weight = 1;
            pageImage = null;
        }

        // Barra inferior
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setBackgroundColor(t.surface);
        bottom.setPadding(dp(10), dp(6), dp(10), dp(10));

        LinearLayout progRow = new LinearLayout(this);
        progRow.setOrientation(LinearLayout.HORIZONTAL);
        progRow.setGravity(Gravity.CENTER_VERTICAL);
        Button prev = btn("◀", t.surface, t.text);
        prev.setOnClickListener(v -> stepUnit(rtl && isPageFormat(current) ? 1 : -1));
        progRow.addView(prev, lpWrap());
        progressSeek = new SeekBar(this);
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
        next.setOnClickListener(v -> stepUnit(rtl && isPageFormat(current) ? -1 : 1));
        progRow.addView(next, lpWrap());
        bottom.addView(progRow, lpMatch());

        progressLabel = tv("", 13, t.muted, false);
        progressLabel.setGravity(Gravity.CENTER);
        bottom.addView(progressLabel, lpMatch());

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setGravity(Gravity.CENTER);
        String[][] toolDefs = isPageFormat(current)
                ? new String[][]{{"🔖", "bm"}, {"Aa", "aa"}, {"⛶", "fs"}, {"⇄", "rtl"}}
                : new String[][]{{"☰", "toc"}, {"🔖", "bm"}, {"🖍", "hl"}, {"🔊", "tts"}, {"🔍", "search"}, {"Aa", "aa"}};
        for (String[] def : toolDefs) {
            Button tb = btn(def[0], t.surface, t.text);
            tb.setTextSize(17);
            final String action = def[1];
            tb.setOnClickListener(v -> readerTool(action));
            LinearLayout.LayoutParams tp = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT);
            tp.weight = 1;
            tools.addView(tb, tp);
        }
        bottom.addView(tools, lpMatch());
        root.addView(bottom, lpMatch());

        applySystemInsets(root);
        setContentView(root);
        renderUnit(current.unitRatio);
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
        if (!isPageFormat(current) && delta != 0 && readerScroll != null) {
            // Primero avanza por pantallas dentro del capítulo, como pasar página.
            int max = readerText.getHeight() - readerScroll.getHeight();
            int y = readerScroll.getScrollY();
            int step = (int) (readerScroll.getHeight() * 0.88);
            if (delta > 0 && y < max - dp(10)) {
                readerScroll.smoothScrollTo(0, Math.min(max, y + step));
                handler.postDelayed(this::saveReaderPosition, 450);
                return;
            }
            if (delta < 0 && y > dp(10)) {
                readerScroll.smoothScrollTo(0, Math.max(0, y - step));
                handler.postDelayed(this::saveReaderPosition, 450);
                return;
            }
        }
        goToUnit(unit + delta, delta < 0 ? 1 : 0);
    }

    private void goToUnit(int target, double ratio) {
        if (current == null) return;
        int clamped = Math.max(0, Math.min(target, current.totalUnits - 1));
        if (clamped == unit && target != unit) {
            toast(target < 0 ? "Ya estás al inicio" : "Ya estás al final 🎉");
            if (target >= current.totalUnits) {
                current.finished = true; current.progress = 1; saveData();
            }
            return;
        }
        unit = clamped;
        renderUnit(ratio);
    }

    private void renderUnit(double ratio) {
        Theme t = theme();
        if (progressSeek != null) progressSeek.setProgress(unit);
        updateProgressLabel(unit);
        if (isPageFormat(current)) {
            renderPage();
        } else {
            if (unit >= chapterTexts.size()) return;
            float fontSize = prefs.getInt("fontSize", 18);
            float line = prefs.getInt("lineSpacing", 145) / 100f;
            readerText.setTextSize(fontSize);
            readerText.setLineSpacing(0, line);
            readerText.setTextColor(t.text);
            readerText.setBackgroundColor(t.bg);
            int fam = prefs.getInt("fontFamily", 0);
            readerText.setTypeface(fam == 1 ? Typeface.SANS_SERIF
                    : fam == 2 ? Typeface.MONOSPACE : Typeface.SERIF);
            String title = unit < chapterTitles.size() ? chapterTitles.get(unit) : "";
            readerText.setText((title.isEmpty() ? "" : title + "\n\n") + chapterTexts.get(unit));
            readerScroll.post(() -> {
                int max = readerText.getHeight() - readerScroll.getHeight();
                readerScroll.scrollTo(0, max > 0 ? (int) (max * ratio) : 0);
            });
        }
        if (isPageFormat(current)) { saveReaderPosition(); saveData(); }
        else handler.postDelayed(() -> { saveReaderPosition(); saveData(); }, 700);
    }

    private void renderPage() {
        final Book b = current;
        final int page = unit;
        new Thread(() -> {
            Bitmap bmp = null;
            try {
                if (b.format.equals("CBZ")) {
                    byte[] bytes = readZipEntry(bookFile(b), cbzEntries.get(page), 24 * 1024 * 1024);
                    if (bytes != null) {
                        BitmapFactory.Options o = new BitmapFactory.Options();
                        o.inJustDecodeBounds = true;
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
                        int sample = 1;
                        while (o.outWidth / (sample * 2) >= 1600) sample *= 2;
                        o.inJustDecodeBounds = false; o.inSampleSize = sample;
                        bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
                        if (prefs.getBoolean("doublePage", false) && page + 1 < cbzEntries.size() && bmp != null) {
                            byte[] b2 = readZipEntry(bookFile(b), cbzEntries.get(page + 1), 24 * 1024 * 1024);
                            Bitmap second = b2 == null ? null : BitmapFactory.decodeByteArray(b2, 0, b2.length, o);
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
                        int w = 1400;
                        int h = Math.max(1, w * pg.getHeight() / Math.max(1, pg.getWidth()));
                        bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                        bmp.eraseColor(Color.WHITE);
                        pg.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                        pg.close();
                    }
                }
            } catch (Exception ignored) { }
            final Bitmap bmpF = bmp;
            handler.post(() -> {
                if (current == b && unit == page && pageImage != null) {
                    if (bmpF != null) pageImage.setBitmap(bmpF);
                    else toast("No se pudo mostrar esta página");
                }
            });
        }).start();
    }

    private void readerMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        if (!isPageFormat(current)) {
            pm.getMenu().add("☰ Capítulos");
            pm.getMenu().add("🔊 Leer en voz alta");
            pm.getMenu().add("🔍 Buscar en el libro");
            pm.getMenu().add(autoScrolling ? "⏸ Detener desplazamiento automático" : "⏩ Desplazamiento automático");
            pm.getMenu().add("↗ Compartir fragmento");
        }
        pm.getMenu().add("🔖 Marcadores");
        if (!isPageFormat(current)) {
            pm.getMenu().add("🖍 Subrayar selección");
            pm.getMenu().add("📖 Diccionario / traducir selección");
            pm.getMenu().add("🖍 Ver subrayados de este libro");
        }
        pm.getMenu().add("🎨 Tema: " + theme().name);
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
            else if (s.startsWith("🔖")) showBookmarks();
            else if (s.contains("Subrayar")) addHighlight();
            else if (s.contains("Diccionario")) dictionarySelection();
            else if (s.contains("Ver subrayados")) bookHighlights();
            else if (s.startsWith("🎨")) pickTheme(() -> { saveReaderPosition(); showReader(); });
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

    private void showChapters() {
        String[] items = new String[chapterTitles.size()];
        for (int i = 0; i < items.length; i++)
            items[i] = (i == unit ? "▶ " : "") + (i + 1) + ". " + chapterTitles.get(i);
        new AlertDialog.Builder(this).setTitle("Capítulos")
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
        new AlertDialog.Builder(this).setTitle("Marcadores")
                .setItems(items, (d, i) -> {
                    if (i == 0) addBookmark();
                    else bookmarkOptions(mine.get(i - 1));
                }).show();
    }

    private void addBookmark() {
        saveReaderPosition();
        EditText note = new EditText(this);
        note.setHint("Nota (opcional)");
        String label = isPageFormat(current)
                ? "Página " + (unit + 1)
                : "Cap. " + (unit + 1) + (unit < chapterTitles.size() ? " · " + chapterTitles.get(unit) : "")
                        + " (" + Math.round(current.unitRatio * 100) + "%)";
        new AlertDialog.Builder(this).setTitle("🔖 " + label).setView(note)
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
        new AlertDialog.Builder(this).setTitle("🔖 " + m.label)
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
        new AlertDialog.Builder(this).setTitle("Todos los marcadores")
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
        EditText q = new EditText(this);
        q.setHint("Palabra o frase…");
        new AlertDialog.Builder(this).setTitle("🔍 Buscar en el libro").setView(q)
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
                    new AlertDialog.Builder(this)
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
            } else {
                readerScroll.scrollBy(0, Math.max(1, prefs.getInt("autoSpeed", 2)));
            }
            handler.postDelayed(this, 50);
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

    // Ajustes de lectura
    private void readerSettings() {
        Theme t = theme();
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(14), dp(22), dp(14));
        sv.addView(box);

        box.addView(tv("Tema", 16, t.text, true));
        HorizontalScrollView thScroll = new HorizontalScrollView(this);
        LinearLayout thRow = new LinearLayout(this);
        thRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < THEMES.length; i++) {
            final int idx = i;
            Button tb = btn((i == prefs.getInt("theme", 0) ? "✓ " : "") + THEMES[i].name,
                    THEMES[i].bg, THEMES[i].text);
            tb.setOnClickListener(v -> {
                prefs.edit().putInt("theme", idx).apply();
                saveReaderPosition();
                showReader();
            });
            LinearLayout.LayoutParams tp = lpWrap(); tp.rightMargin = dp(8);
            thRow.addView(tb, tp);
        }
        thScroll.addView(thRow);
        box.addView(thScroll, lpMatch());

        addSettingSeek(box, t, "Tamaño de letra", 12, 34, prefs.getInt("fontSize", 18), "fontSize", " sp");
        addSettingSeek(box, t, "Interlineado", 100, 220, prefs.getInt("lineSpacing", 145), "lineSpacing", "%");
        addSettingSeek(box, t, "Márgenes", 6, 56, prefs.getInt("margin", 22), "margin", " dp");
        addSettingSeek(box, t, "Velocidad desplazamiento automático", 1, 8, prefs.getInt("autoSpeed", 2), "autoSpeed", "");

        String[] fams = {"Serif (libro clásico)", "Sans (moderna)", "Monoespaciada"};
        Button famBtn = btn("Fuente: " + fams[prefs.getInt("fontFamily", 0)], t.surface, t.text);
        famBtn.setOnClickListener(v -> {
            int next = (prefs.getInt("fontFamily", 0) + 1) % fams.length;
            prefs.edit().putInt("fontFamily", next).apply();
            famBtn.setText("Fuente: " + fams[next]);
            applyTextSettings();
        });
        LinearLayout.LayoutParams fp = lpMatch(); fp.topMargin = dp(14);
        box.addView(famBtn, fp);

        CheckBox keep = new CheckBox(this);
        keep.setText("Mantener pantalla encendida al leer");
        keep.setTextColor(t.text);
        keep.setChecked(prefs.getBoolean("keepScreen", false));
        keep.setOnCheckedChangeListener((v, checked) -> {
            prefs.edit().putBoolean("keepScreen", checked).apply();
            applyWindow(theme());
        });
        box.addView(keep, lpMatch());

        CheckBox fs = new CheckBox(this);
        fs.setText("Pantalla completa en el lector");
        fs.setTextColor(t.text);
        fs.setChecked(prefs.getBoolean("fullscreen", false));
        fs.setOnCheckedChangeListener((v, checked) -> {
            prefs.edit().putBoolean("fullscreen", checked).apply();
            if (checked) enterFullscreen(); else exitFullscreen();
        });
        box.addView(fs, lpMatch());

        addSettingSeek(box, t, "Brillo propio (0 = del teléfono)", 0, 100, prefs.getInt("brightness", 0), "brightness", "%");
        addSettingSeek(box, t, "Meta diaria de lectura", 5, 180, prefs.getInt("dailyGoalMin", 20), "dailyGoalMin", " min");
        CheckBox vol = new CheckBox(this);
        vol.setText("Pasar página con botones de volumen");
        vol.setTextColor(t.text);
        vol.setChecked(prefs.getBoolean("volumeKeys", false));
        vol.setOnCheckedChangeListener((v, checked) -> prefs.edit().putBoolean("volumeKeys", checked).apply());
        box.addView(vol, lpMatch());
        CheckBox night = new CheckBox(this);
        night.setText("Modo noche automático (19:00–07:00)");
        night.setTextColor(t.text);
        night.setChecked(prefs.getBoolean("autoNight", false));
        night.setOnCheckedChangeListener((v, checked) -> prefs.edit().putBoolean("autoNight", checked).apply());
        box.addView(night, lpMatch());
        CheckBox dbl = new CheckBox(this);
        dbl.setText("Manga/cómic: doble página en CBZ");
        dbl.setTextColor(t.text);
        dbl.setChecked(prefs.getBoolean("doublePage", false));
        dbl.setOnCheckedChangeListener((v, checked) -> prefs.edit().putBoolean("doublePage", checked).apply());
        box.addView(dbl, lpMatch());

        new AlertDialog.Builder(this).setTitle("Aa · Ajustes de lectura").setView(sv)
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
        SeekBar seek = new SeekBar(this);
        seek.setMax(max - min);
        seek.setProgress(Math.max(0, Math.min(max - min, value - min)));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                int v = min + p;
                lab.setText(label + ": " + v + suffix);
                prefs.edit().putInt(prefKey, v).apply();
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
        readerText.setTextSize(prefs.getInt("fontSize", 18));
        readerText.setLineSpacing(0, prefs.getInt("lineSpacing", 145) / 100f);
        int fam = prefs.getInt("fontFamily", 0);
        readerText.setTypeface(fam == 1 ? Typeface.SANS_SERIF
                : fam == 2 ? Typeface.MONOSPACE : Typeface.SERIF);
        int margin = prefs.getInt("margin", 22);
        readerText.setPadding(dp(margin), dp(18), dp(margin), dp(60));
        readerText.setTextColor(t.text);
        applyBrightness();
    }

    // ---------- Voz (TTS) ----------
    private void initTts() {
        tts = new TextToSpeech(this, status -> {
            ttsReady = status == TextToSpeech.SUCCESS;
            if (ttsReady) {
                int r = tts.setLanguage(new Locale("es", "MX"));
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED)
                    tts.setLanguage(new Locale("es"));
                tts.setSpeechRate(prefs.getInt("ttsRate", 100) / 100f);
            }
        });
    }

    private void ttsDialog() {
        Theme t = theme();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(14), dp(22), dp(14));
        box.addView(tv(ttsReady
                ? "Te leo el capítulo actual en voz alta con la voz del teléfono."
                : "La voz del teléfono todavía no está lista. Espera unos segundos o revisa Ajustes → Accesibilidad → Texto a voz.",
                15, t.text, false));
        TextView rateLab = tv("Velocidad: " + prefs.getInt("ttsRate", 100) + "%", 15, t.text, false);
        LinearLayout.LayoutParams rp = lpMatch(); rp.topMargin = dp(16);
        box.addView(rateLab, rp);
        SeekBar rate = new SeekBar(this);
        rate.setMax(150); // 50% a 200%
        rate.setProgress(prefs.getInt("ttsRate", 100) - 50);
        rate.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                int v = 50 + p;
                rateLab.setText("Velocidad: " + v + "%");
                prefs.edit().putInt("ttsRate", v).apply();
                if (ttsReady) tts.setSpeechRate(v / 100f);
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        box.addView(rate, lpMatch());

        new AlertDialog.Builder(this).setTitle("🔊 Leer en voz alta").setView(box)
                .setPositiveButton("▶ Leer capítulo", (d, i) -> speakChapter())
                .setNeutralButton("⏹ Detener", (d, i) -> { if (tts != null) tts.stop(); })
                .setNegativeButton("Cerrar", null).show();
    }

    private void speakChapter() {
        if (!ttsReady) { toast("La voz aún no está lista"); return; }
        if (unit >= chapterTexts.size()) return;
        String text = chapterTexts.get(unit);
        tts.stop();
        tts.setSpeechRate(prefs.getInt("ttsRate", 100) / 100f);
        int chunk = 3200;
        boolean first = true;
        for (int i = 0; i < text.length(); i += chunk) {
            String part = text.substring(i, Math.min(text.length(), i + chunk));
            tts.speak(part, first ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD,
                    null, "cap" + unit + "_" + i);
            first = false;
        }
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
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    byte[] buf = new byte[65536]; int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                JSONObject root = new JSONObject(out.toString("UTF-8"));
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

    // ---------- v1.1: colecciones, portada, subrayados, diccionario, respaldo completo ----------
    private void editCollectionTags(Book b) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(10), dp(22), dp(10));
        EditText col = new EditText(this);
        col.setHint("Colección (ej. Novela, Manga, Derecho)");
        col.setText(b.collection);
        box.addView(col, lpMatch());
        EditText tg = new EditText(this);
        tg.setHint("Etiquetas separadas por coma");
        tg.setText(b.tags);
        box.addView(tg, lpMatch());
        new AlertDialog.Builder(this).setTitle("📁 Colección y etiquetas").setView(box)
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
        String[] colors = {"Amarillo", "Verde", "Rosa", "Azul", "Naranja"};
        new AlertDialog.Builder(this).setTitle("🖍 Subrayar").setItems(colors, (d, i) -> {
            EditText note = new EditText(this);
            note.setHint("Nota (opcional)");
            new AlertDialog.Builder(this).setTitle(colors[i] + ": «" + sel.substring(0, Math.min(80, sel.length())) + "…»")
                    .setView(note)
                    .setPositiveButton("Guardar", (d2, j) -> {
                        Highlight h = new Highlight();
                        h.bookId = current.id; h.unit = unit; h.text = sel;
                        h.note = note.getText().toString().trim(); h.color = colors[i];
                        highlights.add(h); saveData();
                        toast("✓ Subrayado guardado");
                    }).setNegativeButton("Cancelar", null).show();
        }).show();
    }

    private void bookHighlights() {
        List<Highlight> mine = new ArrayList<>();
        for (Highlight h : highlights) if (h.bookId.equals(current.id)) mine.add(h);
        if (mine.isEmpty()) { toast("Este libro aún no tiene subrayados"); return; }
        String[] items = new String[mine.size()];
        for (int i = 0; i < mine.size(); i++) {
            Highlight h = mine.get(i);
            items[i] = "🖍 " + h.color + " · Cap. " + (h.unit + 1) + ": «"
                    + h.text.substring(0, Math.min(70, h.text.length())) + "…»"
                    + (h.note.isEmpty() ? "" : " — " + h.note);
        }
        new AlertDialog.Builder(this).setTitle("Subrayados").setItems(items, (d, i) -> {
            Highlight h = mine.get(i);
            new AlertDialog.Builder(this).setTitle("🖍 " + h.color)
                    .setMessage("«" + h.text + "»" + (h.note.isEmpty() ? "" : "\n\nNota: " + h.note))
                    .setPositiveButton("Ir al capítulo", (d2, j) -> goToUnit(h.unit, 0))
                    .setNeutralButton("Eliminar", (d2, j) -> { highlights.remove(h); saveData(); toast("Subrayado eliminado"); })
                    .setNegativeButton("Cerrar", null).show();
        }).show();
    }

    private void allHighlights() {
        if (highlights.isEmpty()) { toast("Todavía no tienes subrayados"); return; }
        StringBuilder sb = new StringBuilder();
        for (Highlight h : highlights) {
            String title = "Libro eliminado";
            for (Book b : books) if (b.id.equals(h.bookId)) title = b.title;
            sb.append("📚 ").append(title).append(" · Cap. ").append(h.unit + 1)
              .append(" · ").append(h.color).append("\n«").append(h.text).append("»");
            if (!h.note.isEmpty()) sb.append("\nNota: ").append(h.note);
            sb.append("\n\n");
        }
        new AlertDialog.Builder(this).setTitle("🖍 Subrayados y notas (" + highlights.size() + ")")
                .setMessage(sb.toString())
                .setPositiveButton("Compartir / exportar", (d, i) -> {
                    Intent in = new Intent(Intent.ACTION_SEND);
                    in.setType("text/plain");
                    in.putExtra(Intent.EXTRA_SUBJECT, "Mis subrayados — Tu Libro Flow");
                    in.putExtra(Intent.EXTRA_TEXT, sb.toString());
                    startActivity(Intent.createChooser(in, "Exportar subrayados"));
                })
                .setNegativeButton("Cerrar", null).show();
    }

    private void dictionarySelection() {
        String sel = selectedText();
        if (sel.isEmpty()) { toast("Selecciona primero una palabra o frase"); return; }
        String word = sel.split("\\s+")[0].replaceAll("[^\\p{L}\\p{N}-]", "");
        String[] opts = {"📖 Buscar significado de «" + word + "»", "🌐 Traducir selección"};
        new AlertDialog.Builder(this).setTitle("Diccionario").setItems(opts, (d, i) -> {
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
        new AlertDialog.Builder(this).setTitle("🎨 Tema personalizado").setItems(names, (d, i) -> {
            prefs.edit().putBoolean("customTheme", true)
                    .putInt("customBg", Color.parseColor(presets[i][1]))
                    .putInt("customSurface", Color.parseColor(presets[i][2]))
                    .putInt("customText", Color.parseColor(presets[i][3]))
                    .putInt("customAccent", Color.parseColor(presets[i][4])).apply();
            showLibrary();
        }).show();
    }

    private Book importZipBooks(Uri uri) throws Exception {
        Book last = null; int count = 0;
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
                else if (lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".fb2") || lower.endsWith(".html")) format = "TXT";
                if (format == null) continue;
                Book b = new Book();
                b.format = format;
                b.title = name.replaceAll("(?i)\\.(epub|pdf|txt|md|cbz|fb2|html)$", "").replace('_', ' ');
                b.fileName = b.id + "." + format.toLowerCase(Locale.ROOT);
                long total = 0;
                try (OutputStream out = new FileOutputStream(bookFile(b))) {
                    byte[] buf = new byte[65536]; int n;
                    while ((n = zin.read(buf)) > 0) { out.write(buf, 0, n); total += n; if (total > 300L*1024*1024) throw new Exception("libro demasiado grande en el ZIP"); }
                }
                b.size = total;
                try { extractMetadata(b); } catch (Exception ignored) { }
                books.add(0, b); last = b; count++;
            }
        }
        if (last == null) throw new Exception("el ZIP no traía libros EPUB/PDF/TXT/CBZ");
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
                int files = 0;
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
                        try (OutputStream out = new FileOutputStream(dest)) {
                            byte[] buf = new byte[65536]; int n; long total = 0;
                            while ((n = zin.read(buf)) > 0) { out.write(buf, 0, n); total += n; if (total > 500L*1024*1024) throw new Exception("archivo demasiado grande"); }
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
