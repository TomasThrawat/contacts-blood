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
    private static native String takeDial();

    private final Handler ui = new Handler(Looper.getMainLooper());
    private BloodView view;
    private final Runnable poll = new Runnable() {
        @Override public void run() {
            String number = takeDial();
            if (number != null) startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)));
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
        ui.post(poll);
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) load();
    }

    @Override protected void onPause() {
        ui.removeCallbacks(poll);
        super.onPause();
    }

    private void load() {
        new Thread(() -> {
            LinkedHashSet<String> rows = new LinkedHashSet<>();
            try (Cursor c = getContentResolver().query(Phone.CONTENT_URI,
                    new String[] { Phone.DISPLAY_NAME, Phone.NUMBER }, null, null, Phone.DISPLAY_NAME)) {
                while (c != null && c.moveToNext()) {
                    String name = c.getString(0), number = c.getString(1);
                    if (name != null && number != null)
                        rows.add(name.replaceAll("[\t\r\n]", " ") + "\t" + number.replaceAll("[\t\r\n]", " "));
                }
            }
            send(String.join("\n", rows).getBytes(StandardCharsets.UTF_8));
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
