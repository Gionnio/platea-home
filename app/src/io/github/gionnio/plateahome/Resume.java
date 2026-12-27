package io.github.gionnio.plateahome;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * What there is to go on watching in Platea, as Platea itself shares it: a small list kept on the TV, which only this
 * launcher may read. No network, and nothing is copied or kept here.
 */
final class Resume {
    static final String PLATEA = "com.github.gionnio.platea";
    private static final Uri LIST = Uri.parse("content://com.github.gionnio.platea.resume/items");
    private static final int MAX = 2;

    static final class Item {
        String title, episode;
        long position, duration;
        Intent intent;

        float done() { return duration <= 0 ? 0 : Math.min(1f, position / (float) duration); }

        /** "S2:E5, 18 min left" */
        String line(Context c) {
            long min = Math.max(1, Math.round((duration - position) / 60000.0));
            String time = min < 60 ? c.getString(R.string.minutes, min) : c.getString(R.string.hours_minutes, min / 60, min % 60);
            if (position > 0) time = c.getString(R.string.time_left, time);
            if (duration <= 0) time = "";
            return episode.isEmpty() ? time : time.isEmpty() ? episode : episode + ", " + time;
        }

        void open(Context c) {
            try { c.startActivity(intent); } catch (ActivityNotFoundException | SecurityException e) { Apps.open(c, PLATEA); }
        }
    }

    interface Done { void onResumeItems(List<Item> items); }

    private static final ExecutorService READER = Executors.newSingleThreadExecutor();
    /** The last list read, so that Home has something to show at once. */
    static List<Item> last = new ArrayList<>();

    private Resume() {}

    static void load(Context context, Done done) {
        if (!Store.resume(context)) {
            last = new ArrayList<>();
            done.onResumeItems(last);
            return;
        }
        Context c = context.getApplicationContext();
        READER.execute(() -> {
            List<Item> out = read(c);
            new Handler(Looper.getMainLooper()).post(() -> { last = out; done.onResumeItems(out); });
        });
    }

    /** Calls back when Platea changes its list, which it does a moment after a film is left. */
    static ContentObserver watch(Context c, Runnable changed) {
        ContentObserver o = new ContentObserver(new Handler(Looper.getMainLooper())) {
            @Override public void onChange(boolean self) { changed.run(); }
        };
        try { c.getContentResolver().registerContentObserver(LIST, true, o); return o; }
        catch (SecurityException e) { return null; }   // Android refuses it where Platea doesn't share a list.
    }

    private static List<Item> read(Context c) {
        List<Item> out = new ArrayList<>();
        try (Cursor q = c.getContentResolver().query(LIST, null, null, null, null)) {
            while (q != null && q.moveToNext() && out.size() < MAX) {
                Item i = new Item();
                i.title = text(q, "title");
                i.episode = text(q, "episode");
                i.position = q.getLong(q.getColumnIndexOrThrow("position"));
                i.duration = q.getLong(q.getColumnIndexOrThrow("duration"));
                i.intent = Intent.parseUri(text(q, "intent"), Intent.URI_INTENT_SCHEME);
                // Whatever the list says, it can only open Platea.
                if (i.title.isEmpty() || i.intent.getComponent() == null || !PLATEA.equals(i.intent.getComponent().getPackageName())) continue;
                i.intent.setSelector(null);
                i.intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                out.add(i);
            }
        } catch (Exception e) {
            // No Platea, or one that doesn't share its list yet.
            return new ArrayList<>();
        }
        return out;
    }

    private static String text(Cursor q, String column) {
        String v = q.getString(q.getColumnIndexOrThrow(column));
        return v == null ? "" : v;
    }
}
