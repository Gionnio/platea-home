package io.github.gionnio.plateahome;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Scenes from the TV's config: one press for a film, the console, the disc player. A scene does one thing the launcher
 * can really do, the same targets as "keys": an app, a link, "hdmi:3" for an input, "sipario" for the screen saver.
 */
final class Scenes {
    static final int MAX = 4;

    static final class Scene {
        String name, line, open;
        int icon, shape;
    }

    private Scenes() {}

    static List<Scene> read(JSONArray a) {
        List<Scene> out = new ArrayList<>();
        for (int i = 0; a != null && i < a.length() && out.size() < MAX; i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Scene s = new Scene();
            s.name = o.optString("name").trim();
            s.line = o.optString("line").trim();
            s.open = o.optString("open").trim();
            switch (o.optString("icon")) {
                case "game": s.icon = IconButton.GAME; break;
                case "disc": s.icon = IconButton.DISC; break;
                case "moon": s.icon = IconButton.SCREENSAVER; break;
                case "music": s.icon = IconButton.MUSIC; break;
                case "tv": s.icon = IconButton.INPUTS; break;
                default: s.icon = IconButton.FILM;
            }
            s.shape = out.size();
            if (!s.name.isEmpty() && !s.open.isEmpty()) out.add(s);
        }
        return out;
    }

    static List<Scene> of(Context c) { return Config.get(c).scenes; }
}
