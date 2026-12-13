package dev.bennett.codexmeter;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.Toast;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

public final class GptWidgetActionActivity extends Activity {
    private static final String CHATGPT = "com.openai.chatgpt";
    private static final Uri HOME = Uri.parse("https://chatgpt.com/");
    private static final int PICK = 31, PHOTO = 32;
    private Uri picture;
    private boolean pickedPhoto;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            String shot = state.getString("picture");
            picture = shot == null ? null : Uri.parse(shot);
            pickedPhoto = state.getBoolean("picked_photo");
            return;
        }
        String action = getIntent().getAction();
        String prefix = "dev.bennett.codexmeter.gptwidget.";
        switch (action == null || !action.startsWith(prefix) ? "" : action.substring(prefix.length())) {
            case "open": openChat(false); finish(); break;
            case "web": openChat(true); finish(); break;
            case "camera": camera(); break;
            case "photo": picker(true); break;
            case "file": picker(false); break;
            default: finish();
        }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (picture != null) out.putString("picture", picture.toString());
        out.putBoolean("picked_photo", pickedPhoto);
    }

    private void openChat(boolean web) {
        Intent app = web ? null : getPackageManager().getLaunchIntentForPackage(CHATGPT);
        try {
            if (app != null) startActivity(app);
            else {
                Intent link = new Intent(Intent.ACTION_VIEW, HOME).addCategory(Intent.CATEGORY_BROWSABLE);
                if (web) link.setSelector(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER));
                startActivity(link);
            }
        } catch (ActivityNotFoundException | SecurityException error) {
            Toast.makeText(this, R.string.gpt_home_no_picker, Toast.LENGTH_SHORT).show();
        }
    }

    @SuppressWarnings("deprecation") private void picker(boolean photo) {
        pickedPhoto = photo;
        if (photo && Build.VERSION.SDK_INT >= 33) {
            try {
                startActivityForResult(new Intent(MediaStore.ACTION_PICK_IMAGES)
                        .setType("image/*"), PICK);
                return;
            } catch (ActivityNotFoundException | SecurityException ignored) {
                // Storage Access Framework also works without the system Photo Picker.
            }
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .setType(photo ? "image/*" : "*/*").addCategory(Intent.CATEGORY_OPENABLE);
        try { startActivityForResult(intent, PICK); }
        catch (ActivityNotFoundException | SecurityException e) { unavailable(); }
    }

    @SuppressWarnings("deprecation") private void camera() {
        pickedPhoto = true;
        try {
            File directory = new File(getCacheDir(), "gpt-widget-photos");
            if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Cache");
            File[] old = directory.listFiles();
            long expires = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1);
            if (old != null) for (File file : old) {
                if (file.isFile() && file.getName().startsWith("gpt-widget-")
                        && file.lastModified() < expires) file.delete();
            }
            File output = File.createTempFile("gpt-widget-", ".jpg", directory);
            picture = FileProvider.getUriForFile(this, getPackageName() + ".gptwidget.files", output);
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                    .putExtra(MediaStore.EXTRA_OUTPUT, picture)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            intent.setClipData(ClipData.newRawUri("photo", picture));
            startActivityForResult(intent, PHOTO);
        } catch (ActivityNotFoundException | IllegalArgumentException | SecurityException | IOException e) {
            unavailable();
        }
    }

    @Override @SuppressWarnings("deprecation")
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK) { finish(); return; }
        if (request != PICK && request != PHOTO) { finish(); return; }
        Uri uri = request == PHOTO ? picture : data == null ? null : data.getData();
        if (uri == null || !"content".equals(uri.getScheme())) { unavailable(); return; }
        openAttachment(uri);
    }

    private void openAttachment(Uri uri) {
        try {
            String mime = getContentResolver().getType(uri);
            if (mime == null) mime = pickedPhoto ? "image/*" : "application/octet-stream";
            Intent share = new Intent(Intent.ACTION_SEND).setPackage(CHATGPT).setType(mime)
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            share.setClipData(ClipData.newRawUri("attachment", uri));
            // The camera or picker already recorded the user's selection. Open the draft,
            // not a chooser or a browser, and never submit a message on the user's behalf.
            startActivity(share);
        } catch (ActivityNotFoundException | IllegalArgumentException | SecurityException error) {
            Toast.makeText(this, R.string.gpt_home_no_share, Toast.LENGTH_LONG).show();
            Intent app = getPackageManager().getLaunchIntentForPackage(CHATGPT);
            if (app != null) {
                try { startActivity(app); }
                catch (ActivityNotFoundException | SecurityException ignored) { }
            }
        } finally {
            finish();
        }
    }

    private void unavailable() {
        Toast.makeText(this, R.string.gpt_home_no_picker, Toast.LENGTH_SHORT).show();
        finish();
    }
}
