/*
 *                 [[ Frozen-Bubble ]]
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * version 2 or 3, as published by the Free Software Foundation.
 */

package com.efortin.frozenbubble;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import org.jfedor.frozenbubble.FrozenBubble;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.sqlite.SQLiteDatabase;

/**
 * Backup and restore: everything the player would want on a new phone,
 * in one <code>.fbhd</code> file (a zip).
 * <ul>
 * <li><code>backup.json</code>: the format, the app and version, when.
 * <li><code>prefs/&lt;file&gt;.json</code>: the settings files (Options,
 *     name, Puzzle progress, Daily Puzzle results and streak, Stats),
 *     each value with its type.
 * <li><code>databases/&lt;name&gt;</code>: the best score databases (each
 *     pack, Arcade, Vs CPU), as they are.
 * </ul>
 * Left out: the music folder (Android's permission to read it belongs
 * to one phone, so it is chosen again) and games in progress (their
 * save files are not meant to move between Android versions).  Restoring
 * keeps this phone's own music folder and games in progress.
 * <p>Restoring replaces this phone's progress, scores, Stats and
 * Options with the backup's.  A file is checked first (it must be a
 * Frozen Bubble HD backup of a format this version reads), and nothing
 * changes unless it all reads.
 */
public final class BackupRestore {
  private BackupRestore() {}

  public static final String MIME      = "application/octet-stream";
  public static final String EXTENSION = ".fbhd";
  /** The backup format this version writes (and the newest it reads). */
  /** 1: 1.4; 2: 1.5 adds packs/ (My Levels).  Reads 1 and 2. */
  private static final int FORMAT = 2;
  /** A backup is small (a few hundred KB); refuse anything huge. */
  private static final long MAX_BYTES = 32L * 1024 * 1024;

  /** Settings kept from this phone on restore, never taken from a file. */
  private static boolean phoneOnly(String key) {
    return CustomMusic.KEY_FOLDER.equals(key) ||
           CustomMusic.KEY_ON.equals(key) ||
           FrozenBubble.SAVED_GAME_MODE.equals(key) ||
           key.startsWith("savedGameDetail_") ||
           "playerSave".equals(key) || "systemSave".equals(key);
  }

  /** The settings files in a backup. */
  private static String[] prefFiles(Context context) {
    return new String[] { Prefs.name(context), FrozenBubble.PREFS_NAME,
                          Stats.FILE };
  }

  /** A file name for a new backup: "FrozenBubbleHD-2026-11-28.fbhd". */
  public static String suggestedName() {
    java.util.Calendar c = java.util.Calendar.getInstance();
    return String.format(java.util.Locale.ROOT,
        "FrozenBubbleHD-%04d-%02d-%02d%s", c.get(java.util.Calendar.YEAR),
        c.get(java.util.Calendar.MONTH) + 1,
        c.get(java.util.Calendar.DAY_OF_MONTH), EXTENSION);
  }

  /*
   * Backing up.
   */

  /** Write a backup of this phone's game data. */
  public static void write(Context context, OutputStream out)
      throws IOException {
    Stats.save();
    try (ZipOutputStream zip = new ZipOutputStream(out)) {
      JSONObject info = new JSONObject();
      try {
        info.put("format", FORMAT);
        info.put("app", context.getPackageName());
        info.put("versionName", versionName(context));
        info.put("created", System.currentTimeMillis());
      } catch (JSONException e) {
        throw new IOException(e);
      }
      put(zip, "backup.json", info.toString().getBytes(StandardCharsets.UTF_8));
      for (String file : prefFiles(context)) {
        put(zip, "prefs/" + file + ".json",
            prefsToJson(context.getSharedPreferences(file, Context.MODE_PRIVATE))
                .getBytes(StandardCharsets.UTF_8));
      }
      for (String db : context.databaseList()) {
        if (!isDatabase(db)) {
          continue;
        }
        checkpoint(context, db);
        put(zip, "databases/" + db, readFile(context.getDatabasePath(db)));
      }
      for (String id : UserPacks.ids(context)) {
        put(zip, "packs/" + id + ".txt", readFile(UserPacks.file(context, id)));
      }
    }
  }

  private static String versionName(Context context) {
    try {
      return context.getPackageManager()
          .getPackageInfo(context.getPackageName(), 0).versionName;
    } catch (Exception e) {
      return "";
    }
  }

  private static void put(ZipOutputStream zip, String name, byte[] data)
      throws IOException {
    zip.putNextEntry(new ZipEntry(name));
    zip.write(data);
    zip.closeEntry();
  }

  /** A database's main file, not its journal or write-ahead log. */
  private static boolean isDatabase(String name) {
    return safeName(name) && !name.endsWith("-journal") &&
           !name.endsWith("-wal") && !name.endsWith("-shm");
  }

  /** Only plain file names: no folders, nothing odd. */
  private static boolean safeName(String name) {
    return name.matches("[A-Za-z0-9_.-]{1,80}") && !name.startsWith(".");
  }

  /**
   * Move everything waiting in a database's write-ahead log into its main
   * file, so the main file alone holds it all.
   */
  private static void checkpoint(Context context, String db) {
    SQLiteDatabase d = null;
    try {
      d = SQLiteDatabase.openDatabase(context.getDatabasePath(db).getPath(),
                                      null, SQLiteDatabase.OPEN_READWRITE);
      d.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).close();
    } catch (RuntimeException e) {
      // Not in WAL mode, or busy: the main file is used as it is.
    } finally {
      if (d != null) {
        d.close();
      }
    }
  }

  private static byte[] readFile(File f) throws IOException {
    try (InputStream in = new java.io.FileInputStream(f)) {
      return readAll(in, MAX_BYTES);
    }
  }

  private static byte[] readAll(InputStream in, long max) throws IOException {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    byte[] buf = new byte[8192];
    int n;
    long total = 0;
    while ((n = in.read(buf)) > 0) {
      total += n;
      if (total > max) {
        throw new IOException("too big");
      }
      bytes.write(buf, 0, n);
    }
    return bytes.toByteArray();
  }

  /** A settings file as JSON: { key: { "t": type, "v": value } }. */
  private static String prefsToJson(SharedPreferences sp) throws IOException {
    JSONObject out = new JSONObject();
    try {
      for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
        if (phoneOnly(e.getKey())) {
          continue;
        }
        Object v = e.getValue();
        JSONObject item = new JSONObject();
        if (v instanceof Boolean) {
          item.put("t", "b").put("v", v);
        }
        else if (v instanceof Integer) {
          item.put("t", "i").put("v", v);
        }
        else if (v instanceof Long) {
          item.put("t", "l").put("v", v);
        }
        else if (v instanceof Float) {
          item.put("t", "f").put("v", ((Float) v).doubleValue());
        }
        else if (v instanceof String) {
          item.put("t", "s").put("v", v);
        }
        else if (v instanceof Set) {
          JSONArray a = new JSONArray();
          for (Object o : (Set<?>) v) {
            a.put(String.valueOf(o));
          }
          item.put("t", "ss").put("v", a);
        }
        else {
          continue;
        }
        out.put(e.getKey(), item);
      }
    } catch (JSONException e) {
      throw new IOException(e);
    }
    return out.toString();
  }

  /*
   * Restoring.
   */

  /** A backup read from a file and checked, ready to restore. */
  public static final class Backup {
    /** When it was made (ms since 1970). */
    public final long created;
    public final String versionName;
    final Map<String, JSONObject> prefs = new HashMap<String, JSONObject>();
    final Map<String, byte[]> databases = new HashMap<String, byte[]>();
    /** My Levels packs; only restored from format 2 (1.5) backups. */
    final Map<String, byte[]> packs = new HashMap<String, byte[]>();
    boolean hasPacks = false;

    Backup(long created, String versionName) {
      this.created     = created;
      this.versionName = versionName;
    }
  }

  /** Not a backup this version can read. */
  public static final class NotABackupException extends IOException {
    NotABackupException(String why) {
      super(why);
    }
  }

  /**
   * Read and check a backup file.  Nothing on the phone changes.
   * @throws NotABackupException if it isn't a Frozen Bubble HD backup
   * (or is from a newer version's format).
   */
  public static Backup read(Context context, InputStream in)
      throws IOException {
    Map<String, byte[]> entries = new HashMap<String, byte[]>();
    long total = 0;
    try (ZipInputStream zip = new ZipInputStream(in)) {
      ZipEntry e;
      while ((e = zip.getNextEntry()) != null) {
        if (e.isDirectory()) {
          continue;
        }
        byte[] data = readAll(zip, MAX_BYTES - total);
        total += data.length;
        entries.put(e.getName(), data);
      }
    } catch (IllegalArgumentException e) {
      throw new NotABackupException("not a zip");
    }
    byte[] infoBytes = entries.get("backup.json");
    if (infoBytes == null) {
      throw new NotABackupException("no backup.json");
    }
    Backup backup;
    try {
      JSONObject info = new JSONObject(new String(infoBytes, StandardCharsets.UTF_8));
      if (!context.getPackageName().equals(info.optString("app")) ||
          (info.optInt("format", 0) < 1) || (info.optInt("format") > FORMAT)) {
        throw new NotABackupException("wrong app or format");
      }
      backup = new Backup(info.optLong("created", 0),
                          info.optString("versionName", ""));
      backup.hasPacks = info.optInt("format") >= 2;
      Set<String> allowed = new HashSet<String>();
      for (String f : prefFiles(context)) {
        allowed.add(f);
      }
      for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
        String name = entry.getKey();
        if (name.startsWith("prefs/") && name.endsWith(".json")) {
          String file = name.substring(6, name.length() - 5);
          if (allowed.contains(file)) {
            backup.prefs.put(file, new JSONObject(
                new String(entry.getValue(), StandardCharsets.UTF_8)));
          }
        }
        else if (name.startsWith("packs/") && name.endsWith(".txt") &&
                 UserPacks.isUser(name.substring(6, name.length() - 4))) {
          backup.packs.put(name.substring(6), entry.getValue());
        }
        else if (name.startsWith("databases/")) {
          String db = name.substring(10);
          if (isDatabase(db)) {
            backup.databases.put(db, entry.getValue());
          }
        }
      }
    } catch (JSONException e) {
      throw new NotABackupException("bad JSON");
    }
    if (backup.prefs.isEmpty()) {
      throw new NotABackupException("no settings");
    }
    return backup;
  }

  /**
   * Replace this phone's game data with a backup's: the settings files
   * (keeping this phone's music folder and games in progress) and the
   * score databases.  Call with no game or score screen open.
   */
  public static void restore(Context context, Backup backup)
      throws IOException {
    // Settings files.
    for (String file : prefFiles(context)) {
      JSONObject values = backup.prefs.get(file);
      if (values == null) {
        continue;
      }
      SharedPreferences sp = context.getSharedPreferences(file, Context.MODE_PRIVATE);
      SharedPreferences.Editor ed = sp.edit();
      for (String key : sp.getAll().keySet()) {
        if (!phoneOnly(key)) {
          ed.remove(key);
        }
      }
      try {
        Iterator<String> keys = values.keys();
        while (keys.hasNext()) {
          String key = keys.next();
          if (phoneOnly(key)) {
            continue;
          }
          JSONObject item = values.getJSONObject(key);
          switch (item.optString("t")) {
            case "b": ed.putBoolean(key, item.getBoolean("v")); break;
            case "i": ed.putInt(key, item.getInt("v")); break;
            case "l": ed.putLong(key, item.getLong("v")); break;
            case "f": ed.putFloat(key, (float) item.getDouble("v")); break;
            case "s": ed.putString(key, item.getString("v")); break;
            case "ss": {
              JSONArray a = item.getJSONArray("v");
              Set<String> set = new HashSet<String>();
              for (int i = 0; i < a.length(); i++) {
                set.add(a.getString(i));
              }
              ed.putStringSet(key, set);
              break;
            }
            default: break;
          }
        }
      } catch (JSONException e) {
        throw new IOException(e);
      }
      ed.commit();
    }
    // Score databases: the backup's, and none of this phone's others.
    for (String db : context.databaseList()) {
      if (isDatabase(db) && !backup.databases.containsKey(db)) {
        context.deleteDatabase(db);
      }
    }
    for (Map.Entry<String, byte[]> entry : backup.databases.entrySet()) {
      String db = entry.getKey();
      context.deleteDatabase(db);    // with its journal / log files
      File f = context.getDatabasePath(db);
      File dir = f.getParentFile();
      if ((dir != null) && !dir.exists()) {
        dir.mkdirs();
      }
      try (OutputStream out = new FileOutputStream(f)) {
        out.write(entry.getValue());
      }
    }
    // My Levels: the backup's packs (a 1.4 backup has none: keep ours).
    if (backup.hasPacks) {
      for (String id : UserPacks.ids(context)) {
        UserPacks.file(context, id).delete();
      }
      File dir = UserPacks.folder(context);
      for (Map.Entry<String, byte[]> entry : backup.packs.entrySet()) {
        try (OutputStream out = new FileOutputStream(new File(dir, entry.getKey()))) {
          out.write(entry.getValue());
        }
      }
    }
    // Counters held in memory start again from the restored file.
    Stats.reload();
  }
}
