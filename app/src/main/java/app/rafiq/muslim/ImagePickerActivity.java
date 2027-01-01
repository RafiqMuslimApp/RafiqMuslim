package app.rafiq.muslim;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.LruCache;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Rafiq's own media sheet, used everywhere the app asks for a photo or a clip: the profile photo, a screenshot
 * attachment, the chat, the khatma group and the story. It opens on the phone's sources («اختيارات»: recent,
 * camera, video clips, WhatsApp, Instagram, other apps) and then shows that source's grid, all in the app's dark
 * green design instead of handing the user to the system gallery.
 *
 * Header: back (inside a source), the camera shortcut, the HD switch, the title and close.
 * HD off (the default) hands over a copy shrunk to 1600px so uploads stay light; on hands over the original.
 * If the photo permission is refused the sheet closes and the caller falls back to the system picker, so nothing
 * in the app stops working.
 */
public class ImagePickerActivity extends Activity {
    static final String EXTRA_MULTIPLE = "multiple";
    static final String EXTRA_VIDEO = "video";
    static final String EXTRA_URIS = "uris";
    static final String EXTRA_HD = "hd";
    static final int FALLBACK = RESULT_FIRST_USER; // permission refused: let the caller use the system picker

    private static final int BG = 0xF20F1A16, INK = 0xFFFFFFFF, MUTED = 0xB3FFFFFF, GREEN = 0xFF3FA37A, CARD = 0x1FFFFFFF;
    private static final int RQ_PERM = 31, RQ_SYS = 32, RQ_CAM = 33, RQ_CAMPERM = 34;
    private static final int MAX_SIDE = 1600;

    private static final int F_RECENT = 0, F_CAMERA = 1, F_VIDEO = 2, F_WHATSAPP = 3, F_INSTAGRAM = 4;

    /** One photo or clip of the phone, with the source it belongs to. */
    private static class Item {
        Uri uri; long bucket; String bucketName; int type; // MediaStore FILE_TYPE_IMAGE / FILE_TYPE_VIDEO
        Item(Uri u, long b, String n, int t) { uri = u; bucket = b; bucketName = n; type = t; }
    }

    private boolean ar, multiple, allowVideo, hd, inAlbum;
    private int filter = F_RECENT;
    private GridView grid;
    private ScrollView albums;
    private LinearLayout albumBox, content;
    private TextView hdChip, title, empty, confirm, back;
    private View progress;
    private final List<Item> all = new ArrayList<>();
    private final List<Uri> photos = new ArrayList<>();
    private final List<Uri> picked = new ArrayList<>();
    private PhotoAdapter adapter;
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private LruCache<String, Bitmap> cache;
    private int cellPx;
    private File camFile;

    static Intent intent(Activity from, boolean multiple, boolean video) {
        return new Intent(from, ImagePickerActivity.class)
                .putExtra(EXTRA_MULTIPLE, multiple)
                .putExtra(EXTRA_VIDEO, video);
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }
    private int px(float v) { return Math.round(dp(v)); }
    private String t(String ar0, String en) { return ar ? ar0 : en; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        ar = !"en".equals(WidgetData.snap(this).optString("lang", "ar"));
        multiple = getIntent().getBooleanExtra(EXTRA_MULTIPLE, false);
        allowVideo = getIntent().getBooleanExtra(EXTRA_VIDEO, false);
        int cacheKb = (int) (Runtime.getRuntime().maxMemory() / 1024 / 10);
        cache = new LruCache<String, Bitmap>(cacheKb) {
            @Override protected int sizeOf(String k, Bitmap v) { return v.getByteCount() / 1024; }
        };

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x99000000);
        root.setOnClickListener(v -> finish());
        root.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(BG);
        g.setCornerRadii(new float[]{dp(26), dp(26), dp(26), dp(26), 0, 0, 0, 0});
        sheet.setBackground(g);
        sheet.setPadding(px(14), px(10), px(14), px(10));
        sheet.setClickable(true);

        View grip = new View(this);
        GradientDrawable gg = new GradientDrawable(); gg.setColor(0x55FFFFFF); gg.setCornerRadius(dp(3));
        grip.setBackground(gg);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(px(40), px(5));
        glp.gravity = Gravity.CENTER_HORIZONTAL; glp.bottomMargin = px(10);
        sheet.addView(grip, glp);

        // header: back + camera + HD (start) - title (centre) - close (end)
        FrameLayout head = new FrameLayout(this);
        head.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(44));
        hlp.bottomMargin = px(6);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.HORIZONTAL);
        left.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout.LayoutParams llp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        llp.leftMargin = px(2);
        left.setLayoutParams(llp);

        // the camera shortcut: a round button at the far left of the sources screen (drawn icon, same weight as the rest)
        android.widget.ImageView cam = new android.widget.ImageView(this);
        cam.setImageResource(R.drawable.ic_cam_logo);
        cam.setColorFilter(INK);
        cam.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
        cam.setPadding(px(9), px(9), px(9), px(9));
        cam.setContentDescription(t("التقاط صورة", "Take a photo"));
        LinearLayout.LayoutParams cmlp = new LinearLayout.LayoutParams(px(40), px(40));
        cmlp.leftMargin = px(2);
        cam.setLayoutParams(cmlp);
        GradientDrawable cbg = new GradientDrawable();
        cbg.setShape(GradientDrawable.OVAL);
        cbg.setColor(CARD);
        cam.setBackground(cbg);
        cam.setOnClickListener(v -> takePhoto());
        left.addView(cam);

        hdChip = new TextView(this); hdChip.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
        hdChip.setText("HD");
        hdChip.setTextSize(12);
        hdChip.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-SemiBold.ttf"));
        hdChip.setGravity(Gravity.CENTER);
        hdChip.setPadding(px(10), px(6), px(10), px(6));
        LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chlp.leftMargin = px(4);
        hdChip.setLayoutParams(chlp);
        hdChip.setOnClickListener(v -> { hd = !hd; paintHd(); });
        hdChip.setVisibility(View.GONE); // shown on the grid screen, not on the sources screen
        left.addView(hdChip);

        title = new TextView(this); title.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
        title.setText(t("اختيارات", "Sources"));
        title.setTextColor(INK);
        title.setTextSize(17);
        title.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-SemiBold.ttf"));
        title.setGravity(Gravity.CENTER);

        // the little arrow beside the title: it goes back to the sources screen
        back = new TextView(this); back.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
        back.setText("\u25BE");
        back.setTextColor(MUTED);
        back.setTextSize(13);
        back.setGravity(Gravity.CENTER);
        back.setPadding(px(7), 0, 0, 0);
        back.setVisibility(View.GONE);
        back.setOnClickListener(v -> showAlbums());

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER);
        titleRow.addView(title);
        titleRow.addView(back);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.CENTER;
        titleRow.setLayoutParams(tlp);

        TextView close = new TextView(this); close.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
        close.setText("✕");
        close.setTextColor(INK);
        close.setTextSize(19);
        close.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams xlp = new FrameLayout.LayoutParams(px(40), px(40));
        xlp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        xlp.rightMargin = px(2);
        close.setLayoutParams(xlp);
        close.setOnClickListener(v -> finish());

        head.addView(left); head.addView(titleRow); head.addView(close);
        sheet.addView(head, hlp);

        empty = new TextView(this); empty.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
        empty.setTextColor(MUTED);
        empty.setTextSize(14);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(0, px(30), 0, px(30));
        empty.setVisibility(View.GONE);
        sheet.addView(empty, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        progress = new android.widget.ProgressBar(this);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(px(34), px(34));
        plp.gravity = Gravity.CENTER_HORIZONTAL;
        plp.topMargin = px(24);
        sheet.addView(progress, plp);

        int screenW = getResources().getDisplayMetrics().widthPixels;
        cellPx = Math.max(px(60), (screenW - px(28) - px(8)) / 3);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        sheet.addView(content, clp);

        // the sources list (first screen)
        albums = new ScrollView(this);
        albumBox = new LinearLayout(this);
        albumBox.setOrientation(LinearLayout.VERTICAL);
        albums.addView(albumBox, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(albums, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // the grid (second screen)
        grid = new GridView(this);
        grid.setNumColumns(3);
        grid.setColumnWidth(cellPx);
        grid.setHorizontalSpacing(px(4));
        grid.setVerticalSpacing(px(4));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        /* مسافة صغيرة فوق الصف الأول: تمنع أي التصاق بمنطقة الهيدر (اللمسة كانت بتضيع في الركن العلوي) */
        grid.setPadding(0, px(8), 0, px(4));
        grid.setClipToPadding(false);
        grid.setVisibility(View.GONE);
        content.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        confirm = new TextView(this); confirm.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
        confirm.setTextColor(Color.WHITE);
        confirm.setTextSize(15);
        confirm.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-SemiBold.ttf"));
        confirm.setGravity(Gravity.CENTER);
        GradientDrawable cg = new GradientDrawable(); cg.setColor(GREEN); cg.setCornerRadius(dp(14));
        confirm.setBackground(cg);
        confirm.setPadding(0, px(13), 0, px(13));
        confirm.setVisibility(View.GONE);
        confirm.setOnClickListener(v -> finishWithPicked());
        LinearLayout.LayoutParams cfp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cfp.topMargin = px(8);
        sheet.addView(confirm, cfp);

        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) (getResources().getDisplayMetrics().heightPixels * 0.86f));
        slp.gravity = Gravity.BOTTOM;
        root.addView(sheet, slp);
        setContentView(root);

        paintHd();
        if (hasPermission()) load();
        else requestPermissions(needed(), RQ_PERM);
    }

    private void paintHd() {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(10));
        if (hd) { d.setColor(GREEN); hdChip.setTextColor(Color.WHITE); }
        else { d.setColor(CARD); hdChip.setTextColor(MUTED); }
        hdChip.setBackground(d);
    }

    private String[] needed() {
        if (Build.VERSION.SDK_INT >= 34) return new String[]{"android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO", "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"};
        if (Build.VERSION.SDK_INT >= 33) return allowVideo
                ? new String[]{"android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO"}
                : new String[]{"android.permission.READ_MEDIA_IMAGES"};
        return new String[]{"android.permission.READ_EXTERNAL_STORAGE"};
    }

    private boolean hasPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            boolean img = checkSelfPermission("android.permission.READ_MEDIA_IMAGES") == PackageManager.PERMISSION_GRANTED;
            boolean vid = !allowVideo || checkSelfPermission("android.permission.READ_MEDIA_VIDEO") == PackageManager.PERMISSION_GRANTED;
            boolean some = Build.VERSION.SDK_INT >= 34 && checkSelfPermission("android.permission.READ_MEDIA_VISUAL_USER_SELECTED") == PackageManager.PERMISSION_GRANTED;
            return (img && vid) || some;
        }
        return checkSelfPermission("android.permission.READ_EXTERNAL_STORAGE") == PackageManager.PERMISSION_GRANTED;
    }

    @Override public void onRequestPermissionsResult(int rq, String[] perms, int[] res) {
        super.onRequestPermissionsResult(rq, perms, res);
        if (rq == RQ_PERM) {
            if (hasPermission()) load();
            else { setResult(FALLBACK); finish(); }
        } else if (rq == RQ_CAMPERM) {
            if (checkSelfPermission("android.permission.CAMERA") == PackageManager.PERMISSION_GRANTED) shoot();
            else Toast.makeText(this, t("من غير إذن الكاميرا مفيش تصوير", "Camera permission is needed"), Toast.LENGTH_SHORT).show();
        }
    }

    private void load() {
        progress.setVisibility(View.VISIBLE);
        final ContentResolver cr = getContentResolver();
        final boolean withVideo = allowVideo;
        pool.execute(() -> {
            final List<Item> found = new ArrayList<>();
            Cursor c = null;
            try {
                Uri base = MediaStore.Files.getContentUri("external");
                String[] cols = new String[]{
                        MediaStore.Files.FileColumns._ID,
                        MediaStore.Files.FileColumns.MEDIA_TYPE,
                        MediaStore.Files.FileColumns.BUCKET_ID,
                        MediaStore.Files.FileColumns.BUCKET_DISPLAY_NAME};
                String sel = MediaStore.Files.FileColumns.MEDIA_TYPE + "=" + MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
                        + (withVideo ? " OR " + MediaStore.Files.FileColumns.MEDIA_TYPE + "=" + MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO : "");
                if (withVideo) sel = "(" + sel + ")";
                c = cr.query(base, cols, sel, null, MediaStore.MediaColumns.DATE_ADDED + " DESC");
                if (c != null) while (c.moveToNext() && found.size() < 6000) {
                    long id = c.getLong(0);
                    int type = c.getInt(1);
                    long bucket = c.getLong(2);
                    String name = c.getString(3);
                    found.add(new Item(ContentUris.withAppendedId(base, id), bucket, name == null ? "" : name, type));
                }
            } catch (Exception ignored) { } finally { if (c != null) try { c.close(); } catch (Exception ignored) { } }
            runOnUiThread(() -> {
                all.clear(); all.addAll(found);
                progress.setVisibility(View.GONE);
                buildAlbums();
                if (all.isEmpty()) {
                    empty.setText(t("مفيش صور على الجهاز", "No photos on this phone"));
                    empty.setVisibility(View.VISIBLE);
                }
            });
        });
    }

    private boolean hasBucket(String needle) {
        for (Item it : all) if (it.bucketName.toLowerCase().contains(needle)) return true;
        return false;
    }

    private int countOf(int f) {
        if (f == F_VIDEO) {
            int n = 0; for (Item it : all) if (it.type == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO) n++;
            return n;
        }
        if (f == F_CAMERA) return countBucket("camera") + countBucket("dcim");
        if (f == F_WHATSAPP) return countBucket("whatsapp");
        if (f == F_INSTAGRAM) return countBucket("instagram");
        return all.size();
    }

    private int countBucket(String needle) {
        int n = 0;
        for (Item it : all) if (it.bucketName.toLowerCase().contains(needle)) n++;
        return n;
    }

    private Uri thumbOf(int f) {
        for (Item it : all) {
            if (f == F_VIDEO) { if (it.type == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO) return it.uri; }
            else if (f == F_CAMERA) { if (it.bucketName.toLowerCase().contains("camera") || it.bucketName.toLowerCase().contains("dcim")) return it.uri; }
            else if (f == F_WHATSAPP) { if (it.bucketName.toLowerCase().contains("whatsapp")) return it.uri; }
            else if (f == F_INSTAGRAM) { if (it.bucketName.toLowerCase().contains("instagram")) return it.uri; }
            else return it.uri;
        }
        return null;
    }

    /** The first screen: where the media comes from, in the app's design. */
    private void buildAlbums() {
        albumBox.removeAllViews();
        addRow(F_RECENT, t("المستخدمة حديثًا", "Recent"));
        addRow(F_CAMERA, t("الكاميرا", "Camera"));
        if (allowVideo && countOf(F_VIDEO) > 0) addRow(F_VIDEO, t("مقاطع فيديو", "Video clips"));
        if (hasBucket("whatsapp")) addRow(F_WHATSAPP, t("واتساب", "WhatsApp"));
        if (hasBucket("instagram")) addRow(F_INSTAGRAM, t("إنستجرام", "Instagram"));
        addActionRow(t("المزيد من التطبيقات", "More apps"), () -> openSystemPicker());
        addActionRow(t("عرض المزيد", "Show more"), () -> openSystemPicker(true));
    }

    private void addRow(final int f, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(6), px(10), px(6), px(10));
        row.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        ImageView thumb = new ImageView(this);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(px(56), px(56));
        thumb.setLayoutParams(tp);
        thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        GradientDrawable tb = new GradientDrawable(); tb.setColor(0xFF1A2420); tb.setCornerRadius(dp(12));
        thumb.setBackground(tb);
        thumb.setClipToOutline(true);
        row.addView(thumb);
        final Uri tu = thumbOf(f);
        if (tu != null) pool.execute(() -> {
            final Bitmap bm = thumb(tu);
            if (bm == null) return;
            runOnUiThread(() -> thumb.setImageBitmap(bm));
        });

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = px(12); lp.rightMargin = px(12);
        texts.setLayoutParams(lp);
        texts.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = new TextView(this); name.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
        name.setText(label);
        name.setTextColor(INK);
        name.setTextSize(16);
        name.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-SemiBold.ttf"));
        TextView count = new TextView(this); count.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
        count.setText(t("عنصر ", "") + countOf(f) + (ar ? "" : " items"));
        count.setTextColor(MUTED);
        count.setTextSize(12);
        texts.addView(name); texts.addView(count);
        row.addView(texts);

        TextView tick = new TextView(this); tick.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
        tick.setText("✓");
        tick.setTextColor(GREEN);
        tick.setTextSize(18);
        tick.setGravity(Gravity.CENTER);
        tick.setLayoutParams(new LinearLayout.LayoutParams(px(28), px(28)));
        tick.setVisibility(filter == f && inAlbum ? View.VISIBLE : View.GONE);
        row.addView(tick);

        // every row that opens something carries the same chevron, so the shape reads the same all the way down
        TextView chev = new TextView(this); chev.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
        chev.setText(ar ? "‹" : "›");
        chev.setTextColor(MUTED);
        chev.setTextSize(18);
        chev.setGravity(Gravity.CENTER);
        chev.setLayoutParams(new LinearLayout.LayoutParams(px(24), px(28)));
        row.addView(chev);

        row.setOnClickListener(v -> showGrid(f, label));
        albumBox.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void addActionRow(String label, Runnable go) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(6), px(14), px(6), px(14));
        row.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        TextView name = new TextView(this); name.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
        name.setText(label);
        name.setTextColor(INK);
        name.setTextSize(16);
        name.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-SemiBold.ttf"));
        name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        name.setPadding(px(12), 0, px(12), 0);
        row.addView(name);
        TextView chev = new TextView(this); chev.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
        chev.setText(ar ? "‹" : "›");
        chev.setTextColor(MUTED);
        chev.setTextSize(18);
        chev.setGravity(Gravity.CENTER);
        chev.setLayoutParams(new LinearLayout.LayoutParams(px(28), px(28)));
        row.addView(chev);
        row.setOnClickListener(v -> go.run());
        albumBox.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void showAlbums() {
        inAlbum = false;
        back.setVisibility(View.GONE);
        hdChip.setVisibility(View.GONE);
        title.setText(t("اختيارات", "Sources"));
        grid.setVisibility(View.GONE);
        albums.setVisibility(View.VISIBLE);
        buildAlbums();
    }

    private void showGrid(int f, String label) {
        filter = f;
        inAlbum = true;
        back.setVisibility(View.VISIBLE);
        hdChip.setVisibility(View.VISIBLE);
        title.setText(label);
        albums.setVisibility(View.GONE);
        grid.setVisibility(View.VISIBLE);
        empty.setVisibility(View.GONE);
        photos.clear();
        for (Item it : all) {
            boolean keep;
            String n = it.bucketName.toLowerCase();
            if (f == F_VIDEO) keep = it.type == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO;
            else if (f == F_CAMERA) keep = n.contains("camera") || n.contains("dcim");
            else if (f == F_WHATSAPP) keep = n.contains("whatsapp");
            else if (f == F_INSTAGRAM) keep = n.contains("instagram");
            else keep = true;
            if (keep) photos.add(it.uri);
        }
        if (photos.isEmpty()) {
            empty.setText(t("مفيش حاجة في المصدر ده", "Nothing in this source"));
            empty.setVisibility(View.VISIBLE);
            grid.setVisibility(View.GONE);
            return;
        }
        adapter = new PhotoAdapter();
        grid.setAdapter(adapter);
        /* مسار ضغط تاني على مستوى الشبكة: لو خلية ما استقبلتش اللمسة لأي سبب، الضغط على العنصر نفسه بيفتحه */
        grid.setOnItemClickListener((parent, view, position, id) -> {
            try { if (position >= 0 && position < photos.size()) toggle(photos.get(position)); } catch (Exception ignored) { }
        });
        /* تحديد الخلية الأولى كان بيخلي أول ضغطة عليها تتحول لـ«تحديد» مش «فتح» — شلناه وقفلنا التركيز */
        grid.setSelection(-1);
        grid.setFocusable(false);
        grid.setFocusableInTouchMode(false);
        grid.setClickable(true);
        grid.setVerticalScrollBarEnabled(false);
        grid.setOverScrollMode(View.OVER_SCROLL_NEVER);
        grid.setOnTouchListener((v, e) -> { if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) v.getParent().requestDisallowInterceptTouchEvent(true); return false; });
    }

    private boolean isVideo(Uri u) {
        try { String ty = getContentResolver().getType(u); return ty != null && ty.startsWith("video/"); } catch (Exception e) { return false; }
    }

    private void toggle(Uri u) {
        if (!multiple) { picked.clear(); picked.add(u); finishWithPicked(); return; }
        if (picked.contains(u)) picked.remove(u); else picked.add(u);
        if (adapter != null) adapter.notifyDataSetChanged();
        confirm.setVisibility(picked.isEmpty() ? View.GONE : View.VISIBLE);
        if (!picked.isEmpty()) confirm.setText(t("إرفاق ", "Attach ") + picked.size());
    }

    private void finishWithPicked() {
        if (picked.isEmpty()) { finish(); return; }
        hd = hd; // the switch travels with the answer so the caller can keep the original bytes
        final List<Uri> chosen = new ArrayList<>(picked);
        if (hd) { hand(chosen); return; }
        progress.setVisibility(View.VISIBLE);
        content.setVisibility(View.GONE);
        confirm.setVisibility(View.GONE);
        pool.execute(() -> {
            ArrayList<String> out = new ArrayList<>();
            for (Uri u : chosen) {
                Uri small = null;
                try { small = isVideo(u) ? null : shrink(u); } catch (Exception ignored) { } // a clip is handed over as it is; only photos are shrunk
                out.add((small != null ? small : u).toString()); // فشل التصغير ما يضيّعش الصورة: بنرجّع الأصل
            }
            runOnUiThread(() -> {
                Intent d = new Intent();
                d.putStringArrayListExtra(EXTRA_URIS, out);
                d.putExtra(EXTRA_HD, hd);
                setResult(RESULT_OK, d);
                finish();
            });
        });
    }

    private void hand(List<Uri> chosen) {
        ArrayList<String> out = new ArrayList<>();
        for (Uri u : chosen) out.add(u.toString());
        Intent d = new Intent();
        d.putStringArrayListExtra(EXTRA_URIS, out);
        d.putExtra(EXTRA_HD, hd);
        setResult(RESULT_OK, d);
        finish();
    }

    /** A copy at most 1600px on the long side, so an upload stays light; null if it could not be read. */
    private Uri shrink(Uri src) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            InputStream in = getContentResolver().openInputStream(src);
            if (in == null) return null;
            BitmapFactory.decodeStream(in, null, o);
            try { in.close(); } catch (Exception ignored) { }
            if (o.outWidth <= 0 || o.outHeight <= 0) return null;
            int sample = 1;
            while (Math.max(o.outWidth, o.outHeight) / sample > MAX_SIDE * 2) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            in = getContentResolver().openInputStream(src);
            Bitmap bm = BitmapFactory.decodeStream(in, null, o2);
            try { if (in != null) in.close(); } catch (Exception ignored) { }
            if (bm == null) return null;
            int w = bm.getWidth(), h = bm.getHeight(), longSide = Math.max(w, h);
            if (longSide > MAX_SIDE) {
                float s = MAX_SIDE / (float) longSide;
                Bitmap s2 = Bitmap.createScaledBitmap(bm, Math.max(1, Math.round(w * s)), Math.max(1, Math.round(h * s)), true);
                if (s2 != bm) bm.recycle();
                bm = s2;
            }
            File dir = new File(getCacheDir(), "pick");
            if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, "img-" + System.currentTimeMillis() + ".jpg");
            FileOutputStream fos = new FileOutputStream(f);
            bm.compress(Bitmap.CompressFormat.JPEG, 88, fos);
            fos.close();
            bm.recycle();
            return androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".pickfiles", f);
        } catch (Exception e) { return null; }
    }

    /** The camera shortcut: shoot a photo here and hand it over like a picked one. */
    private void takePhoto() {
        if (checkSelfPermission("android.permission.CAMERA") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.CAMERA"}, RQ_CAMPERM);
            return;
        }
        shoot();
    }

    private void shoot() {
        try {
            File dir = new File(getCacheDir(), "pick");
            if (!dir.exists()) dir.mkdirs();
            camFile = new File(dir, "cam-" + System.currentTimeMillis() + ".jpg");
            Uri out = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".pickfiles", camFile);
            Intent cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                    .putExtra(MediaStore.EXTRA_OUTPUT, out)
                    .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(cam, RQ_CAM);
        } catch (Exception e) {
            Toast.makeText(this, t("مفيش كاميرا على الجهاز", "No camera app"), Toast.LENGTH_SHORT).show();
        }
    }

    private void openSystemPicker() { openSystemPicker(false); }

    private void openSystemPicker(boolean anyApp) {
        Intent get = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType(allowVideo ? "*/*" : "image/*");
        if (allowVideo) get.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
        if (multiple) get.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        if (anyApp) get.putExtra(Intent.EXTRA_LOCAL_ONLY, false);
        try { startActivityForResult(get, RQ_SYS); } catch (Exception e) { Toast.makeText(this, t("مفيش معرض", "No gallery app"), Toast.LENGTH_SHORT).show(); }
    }

    @Override protected void onActivityResult(int rq, int res, Intent data) {
        super.onActivityResult(rq, res, data);
        if (rq == RQ_CAM) {
            if (res == RESULT_OK && camFile != null && camFile.length() > 0) {
                Uri u = androidx.core.content.FileProvider.getUriForFile(this, getPackageName() + ".pickfiles", camFile);
                picked.clear(); picked.add(u);
                finishWithPicked();
            }
            return;
        }
        if (rq != RQ_SYS) return;
        ArrayList<String> out = new ArrayList<>();
        if (res == RESULT_OK && data != null) {
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) out.add(data.getClipData().getItemAt(i).getUri().toString());
            } else if (data.getData() != null) out.add(data.getData().toString());
        }
        Intent d = new Intent();
        d.putStringArrayListExtra(EXTRA_URIS, out);
        setResult(out.isEmpty() ? RESULT_CANCELED : RESULT_OK, d);
        finish();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        try { pool.shutdownNow(); } catch (Exception ignored) { }
    }

    private Bitmap thumb(Uri u) {
        String key = u.toString();
        Bitmap b = cache.get(key);
        if (b != null) return b;
        try {
            if (Build.VERSION.SDK_INT >= 29) b = getContentResolver().loadThumbnail(u, new Size(320, 320), null);
            else {
                long id = ContentUris.parseId(u);
                b = MediaStore.Images.Thumbnails.getThumbnail(getContentResolver(), id, MediaStore.Images.Thumbnails.MINI_KIND, null);
            }
        } catch (Exception ignored) { }
        if (b != null) cache.put(key, b);
        return b;
    }

    private class PhotoAdapter extends BaseAdapter {
        @Override public int getCount() { return photos.size(); }
        @Override public Object getItem(int i) { return photos.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(final int pos, View reuse, ViewGroup parent) {
            FrameLayout cell;
            ImageView iv;
            TextView tick, play;
            if (reuse == null) {
                cell = new FrameLayout(ImagePickerActivity.this);
                iv = new ImageView(ImagePickerActivity.this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setBackgroundColor(0xFF1A2420);
                cell.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                tick = new TextView(ImagePickerActivity.this); tick.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
                tick.setText("✓");
                tick.setTextColor(Color.WHITE);
                tick.setTextSize(13);
                tick.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-SemiBold.ttf"));
                tick.setGravity(Gravity.CENTER);
                FrameLayout.LayoutParams tk = new FrameLayout.LayoutParams(px(22), px(22));
                tk.gravity = Gravity.TOP | Gravity.END;
                tk.topMargin = px(5); tk.rightMargin = px(5);
                tick.setLayoutParams(tk);
                cell.addView(tick);
                play = new TextView(ImagePickerActivity.this); play.setTypeface(android.graphics.Typeface.createFromAsset(getApplicationContext().getAssets(), "www/fonts/IBMPlexSansArabic-Regular.ttf"));
                play.setText("▶");
                play.setTextColor(Color.WHITE);
                play.setTextSize(11);
                play.setGravity(Gravity.CENTER);
                GradientDrawable pg = new GradientDrawable();
                pg.setColor(0x99000000); pg.setCornerRadius(dp(9));
                play.setBackground(pg);
                FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(px(22), px(18));
                pl.gravity = Gravity.BOTTOM | Gravity.START;
                pl.leftMargin = px(5); pl.bottomMargin = px(5);
                play.setLayoutParams(pl);
                play.setVisibility(View.GONE);
                cell.addView(play);
                cell.setTag(new Object[]{iv, tick, play});
                // المقاس يتحدد مرة واحدة عند إنشاء الخلية بس: تغييره على خلية معاد استخدامها كان بيمسح علامة
                // GridView الداخلية، فأول خلية (فوق يمين) تترسم من غير ما تتربط بالنافذة واللمسة عليها تضيع.
                cell.setLayoutParams(new GridView.LayoutParams(GridView.LayoutParams.MATCH_PARENT, cellPx));
            } else {
                cell = (FrameLayout) reuse;
                Object[] tags = (Object[]) cell.getTag();
                iv = (ImageView) tags[0]; tick = (TextView) tags[1]; play = (TextView) tags[2];
            }
            final Uri u = photos.get(pos);
            final ImageView target = iv;
            target.setImageDrawable(null);
            final Bitmap cachedB = cache.get(u.toString());
            if (cachedB != null) target.setImageBitmap(cachedB);
            else pool.execute(() -> {
                final Bitmap bm = thumb(u);
                if (bm == null) return;
                runOnUiThread(() -> {
                    Object[] tags = (Object[]) (target.getParent() == null ? new Object[]{null, null} : ((FrameLayout) target.getParent()).getTag());
                    if (tags != null && tags[0] == target) target.setImageBitmap(bm);
                });
            });
            play.setVisibility(allowVideo && isVideo(u) ? View.VISIBLE : View.GONE);
            boolean on = picked.contains(u);
            tick.setVisibility(on ? View.VISIBLE : View.GONE);
            GradientDrawable ring = new GradientDrawable();
            ring.setColor(on ? 0x333FA37A : 0x00000000);
            ring.setStroke(on ? px(2) : 0, GREEN);
            cell.setBackground(ring);
            cell.setOnClickListener(v -> toggle(u));
            // الحواف (علامة الاختيار وزر التشغيل) لا تلتقط اللمسة: الخلية كلها هي اللي بتتضغط، وأول خلية فوق يمين بالذات
            cell.setFocusable(false);
            cell.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            tick.setClickable(false); tick.setFocusable(false);
            play.setClickable(false); play.setFocusable(false);
            iv.setClickable(false); iv.setFocusable(false);
            return cell;
        }
    }
}
