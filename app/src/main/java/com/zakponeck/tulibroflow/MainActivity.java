package com.zakponeck.tulibroflow;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.speech.tts.TextToSpeech;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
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

/**
 * Tu Libro Flow — lector propio de Brandon (zakponeck).
 * EPUB, PDF, TXT y CBZ con biblioteca, temas, marcadores y lectura en voz alta.
 * Código original, sin copiar código ni recursos de Moon+ Reader ni de otra app.
 */
public class MainActivity extends Activity {

    private static final int REQ_IMPORT = 1001;
    private static final int REQ_EXPORT = 1002;
    private static final int REQ_BACKUP = 1003;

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

        JSONObject toJson() throws Exception {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("title", title); o.put("author", author);
            o.put("format", format); o.put("fileName", fileName); o.put("coverName", coverName);
            o.put("added", added); o.put("lastRead", lastRead); o.put("size", size);
            o.put("progress", progress); o.put("unit", unit); o.put("unitRatio", unitRatio);
            o.put("totalUnits", totalUnits); o.put("favorite", favorite);
            o.put("finished", finished); o.put("readingMillis", readingMillis);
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
    private final Handler handler = new Handler(Looper.getMainLooper());

    private String filter = "Todos";
    private String query = "";
    private int sortMode = 0; // 0 reciente, 1 título, 2 autor, 3 progreso
    private boolean gridMode = false;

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
        int i = prefs.getInt("theme", 0);
        if (i < 0 || i >= THEMES.length) i = 0;
        return THEMES[i];
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("tulibroflow", MODE_PRIVATE);
        gridMode = prefs.getBoolean("grid", false);
        sortMode = prefs.getInt("sort", 0);
        loadData();
        initTts();
        showLibrary();
        Intent in = getIntent();
        if (in != null && Intent.ACTION_VIEW.equals(in.getAction()) && in.getData() != null) {
            importUris(Collections.singletonList(in.getData()), true);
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
    private File bookFile(Book b) { return new File(booksDir(), b.fileName); }

    private void loadData() {
        books.clear(); bookmarks.clear();
        try {
            File f = new File(getFilesDir(), "library.json");
            if (f.exists()) {
                JSONArray a = new JSONArray(readTextFile(f));
                for (int i = 0; i < a.length(); i++) books.add(Book.fromJson(a.getJSONObject(i)));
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
        titles.addView(tv("📚 Tu Libro Flow", 26, t.text, true));
        titles.addView(tv(books.size() + " libro(s) · EPUB · PDF · TXT · CBZ", 13, t.muted, false));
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
        String[] filters = {"Todos", "★ Favoritos", "EPUB", "PDF", "TXT", "CBZ", "Terminados"};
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
        Button viewBtn = btn(gridMode ? "☰ Lista" : "▦ Cuadrícula", t.surface, t.text);
        viewBtn.setOnClickListener(v -> {
            gridMode = !gridMode;
            prefs.edit().putBoolean("grid", gridMode).apply();
            showLibrary();
        });
        LinearLayout.LayoutParams vp = lpWrap(); vp.leftMargin = dp(8);
        actions.addView(viewBtn, vp);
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
            if (!q.isEmpty() && !(b.title.toLowerCase(Locale.ROOT).contains(q)
                    || b.author.toLowerCase(Locale.ROOT).contains(q))) continue;
            out.add(b);
        }
        Comparator<Book> cmp;
        switch (sortMode) {
            case 1: cmp = Comparator.comparing((Book b) -> b.title.toLowerCase(Locale.ROOT)); break;
            case 2: cmp = Comparator.comparing((Book b) -> b.author.toLowerCase(Locale.ROOT)); break;
            case 3: cmp = (a, b) -> Double.compare(b.progress, a.progress); break;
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
                    ? "Tu biblioteca está vacía.\n\nToca «＋ Importar libros» y elige archivos EPUB, PDF, TXT o CBZ de tu teléfono. Quedan guardados dentro de la app para leer sin conexión."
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
        if (gridMode) {
            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(3);
            for (Book b : vis) grid.addView(bookGridCell(b, t));
            list.addView(grid, lpMatch());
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
            TextView ph = tv(b.title.isEmpty() ? "📖" : b.title.substring(0, 1).toUpperCase(Locale.ROOT),
                    34, Color.WHITE, true);
            ph.setGravity(Gravity.CENTER);
            ph.setBackground(rounded(color, 10));
            frame.addView(ph, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }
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
        if (!b.author.isEmpty()) info.addView(tv(b.author, 14, t.muted, false));
        String meta = b.format + " · " + humanSize(b.size)
                + (b.totalUnits > 0 ? " · " + b.totalUnits + (isPageFormat(b) ? " páginas" : " capítulos") : "");
        info.addView(tv(meta, 13, t.muted, false));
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
        int w = (getResources().getDisplayMetrics().widthPixels - dp(32)) / 3 - dp(12);
        cell.addView(coverView(b, t, w / Math.max(1, dp(1)), (int) (w * 1.42f) / Math.max(1, dp(1))));
        TextView title = tv((b.favorite ? "★ " : "") + b.title, 13, t.text, true);
        title.setMaxLines(2); title.setGravity(Gravity.CENTER);
        cell.addView(title);
        cell.addView(tv(Math.round(b.progress * 100) + "%", 12, t.accent, true));
        cell.setOnClickListener(v -> openBook(b));
        cell.setOnLongClickListener(v -> { bookMenu(b); return true; });
        GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
        gp.width = (getResources().getDisplayMetrics().widthPixels - dp(32)) / 3;
        gp.height = GridLayout.LayoutParams.WRAP_CONTENT;
        cell.setLayoutParams(gp);
        return cell;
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
                "Reiniciar progreso", "Información", "Eliminar de la biblioteca"};
        new AlertDialog.Builder(this).setTitle(b.title).setItems(opts, (d, i) -> {
            switch (i) {
                case 0: openBook(b); break;
                case 1: b.favorite = !b.favorite; saveData(); showLibrary(); break;
                case 2: b.finished = !b.finished; if (b.finished) b.progress = 1; saveData(); showLibrary(); break;
                case 3: b.progress = 0; b.unit = 0; b.unitRatio = 0; b.finished = false; saveData(); showLibrary(); break;
                case 4: bookInfo(b); break;
                case 5: confirmDelete(b); break;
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
                    bookFile(b).delete();
                    if (!b.coverName.isEmpty()) new File(coversDir(), b.coverName).delete();
                    bookmarks.removeIf(m -> m.bookId.equals(b.id));
                    books.remove(b);
                    saveData(); showLibrary();
                    toast("Libro eliminado");
                })
                .setNegativeButton("Cancelar", null).show();
    }

    private void libraryMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add("🎨 Tema: " + theme().name);
        pm.getMenu().add("↕ Ordenar biblioteca");
        pm.getMenu().add("📊 Estadísticas");
        pm.getMenu().add("🔖 Todos los marcadores");
        pm.getMenu().add("💾 Exportar respaldo (progreso y marcadores)");
        pm.getMenu().add("📥 Importar respaldo");
        pm.getMenu().add("ℹ Acerca de");
        pm.setOnMenuItemClickListener(item -> {
            String s = item.getTitle().toString();
            if (s.startsWith("🎨")) pickTheme(() -> showLibrary());
            else if (s.startsWith("↕")) pickSort();
            else if (s.startsWith("📊")) showStats();
            else if (s.startsWith("🔖")) allBookmarks();
            else if (s.startsWith("💾")) exportBackup();
            else if (s.startsWith("📥")) importBackupPick();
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
            prefs.edit().putInt("theme", i).apply();
            after.run();
        }).show();
    }

    private void pickSort() {
        String[] opts = {"Recientes primero", "Título A-Z", "Autor A-Z", "Mayor progreso"};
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
                + "\nEspacio usado por libros: " + humanSize(size);
        new AlertDialog.Builder(this).setTitle("📊 Estadísticas").setMessage(msg)
                .setPositiveButton("Cerrar", null).show();
    }

    private void about() {
        new AlertDialog.Builder(this).setTitle("Tu Libro Flow v1.0.0")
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
                "application/x-cbz", "application/vnd.comicbook+zip", "application/zip"});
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
        else if (lower.endsWith(".txt") || lower.endsWith(".md")) format = "TXT";
        else {
            String mime = getContentResolver().getType(uri);
            if ("application/pdf".equals(mime)) format = "PDF";
            else if ("application/epub+zip".equals(mime)) format = "EPUB";
            else if (mime != null && mime.startsWith("text/")) format = "TXT";
            else throw new Exception("formato no soportado (usa EPUB, PDF, TXT o CBZ)");
        }
        Book b = new Book();
        b.format = format;
        b.title = name.replaceAll("(?i)\\.(epub|pdf|txt|md|cbz)$", "").replace('_', ' ');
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
        if (current != null && readerStart > 0)
            current.readingMillis += System.currentTimeMillis() - readerStart;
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
                : new String[][]{{"☰", "toc"}, {"🔖", "bm"}, {"🔊", "tts"}, {"🔍", "search"}, {"Aa", "aa"}};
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

        setContentView(root);
        renderUnit(current.unitRatio);
    }

    private void readerTool(String action) {
        switch (action) {
            case "toc": showChapters(); break;
            case "bm": showBookmarks(); break;
            case "tts": ttsDialog(); break;
            case "search": searchInBook(); break;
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
}
