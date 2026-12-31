package com.example.contactsblood;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import org.bloodlang.ui.BloodView;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;

public final class MainActivity extends Activity {
    static { System.loadLibrary("app"); }
    private static native byte[] take(int slot);

    private final Handler ui = new Handler(Looper.getMainLooper());
    private BloodView view;
    private final Runnable poll = new Runnable() {
        @Override public void run() {
            persist();
            byte[] number = take(0);
            if (number != null) startActivity(new Intent(Intent.ACTION_DIAL,
                    Uri.fromParts("tel", new String(number, StandardCharsets.UTF_8), null)));
            ui.postDelayed(this, 100);
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        view = new BloodView(this);
        view.setDarkStatusBarIcons(true);
        view.setFitsSystemWindows(true);
        setContentView(view);
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[] { Manifest.permission.READ_CONTACTS }, 1);
    }

    @Override protected void onResume() {
        super.onResume();
        persist();
        ui.post(poll);
        load();
    }

    @Override protected void onPause() {
        ui.removeCallbacks(poll);
        persist();
        super.onPause();
    }

    private void persist() {
        byte[] data = take(1);
        if (data != null) getSharedPreferences("contacts", MODE_PRIVATE).edit()
                .putString("store", new String(data, StandardCharsets.UTF_8)).apply();
    }

    private void load() {
        String store = getSharedPreferences("contacts", MODE_PRIVATE).getString("store", "");
        boolean allowed = checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
        new Thread(() -> {
            LinkedHashSet<String> rows = new LinkedHashSet<>();
            try (Cursor c = !allowed ? null : getContentResolver().query(Phone.CONTENT_URI,
                    new String[] { Phone.DISPLAY_NAME, Phone.NUMBER }, null, null, Phone.DISPLAY_NAME)) {
                while (c != null && c.moveToNext()) {
                    String name = c.getString(0), number = c.getString(1);
                    if (name != null && number != null)
                        rows.add("P\t" + name.replaceAll("[\t\r\n]", " ") + "\t" + number.replaceAll("[\t\r\n]", " "));
                }
            }
            send((store + String.join("\n", rows)).getBytes(StandardCharsets.UTF_8));
        }).start();
    }

    private void send(byte[] data) {
        ui.post(() -> {
            if (isDestroyed()) return;
            if (view.postEvent(1, data)) view.requestFrame();
            else ui.postDelayed(() -> send(data), 100);
        });
    }
}
