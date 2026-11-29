/*
 *                 [[ Frozen-Bubble ]]
 *
 * This code is distributed under the GNU General Public License
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * version 2 or 3, as published by the Free Software Foundation.
 */

package com.efortin.frozenbubble;

import java.io.File;
import java.io.FileNotFoundException;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

/**
 * Hands a file to another app for Share (My Levels › Share Pack):
 * read-only, only files in the cache's "share" folder, and only to an
 * app the share grants (the provider isn't exported).
 */
public class ShareProvider extends ContentProvider {

  public static String authority(Context context) {
    return context.getPackageName() + ".share";
  }

  /** The folder whose files can be shared. */
  public static File folder(Context context) {
    File dir = new File(context.getCacheDir(), "share");
    dir.mkdirs();
    return dir;
  }

  /** A content:// address for a file in folder(). */
  public static Uri uriFor(Context context, File file) {
    return new Uri.Builder().scheme("content").authority(authority(context))
        .appendPath(file.getName()).build();
  }

  private File fileFor(Uri uri) throws FileNotFoundException {
    String name = uri.getLastPathSegment();
    if ((name == null) || name.contains("/") || name.startsWith(".")) {
      throw new FileNotFoundException();
    }
    File f = new File(folder(getContext()), name);
    if (!f.isFile()) {
      throw new FileNotFoundException();
    }
    return f;
  }

  @Override
  public boolean onCreate() {
    return true;
  }

  @Override
  public ParcelFileDescriptor openFile(Uri uri, String mode)
      throws FileNotFoundException {
    if (!"r".equals(mode)) {
      throw new FileNotFoundException("read only");
    }
    return ParcelFileDescriptor.open(fileFor(uri),
                                     ParcelFileDescriptor.MODE_READ_ONLY);
  }

  @Override
  public String getType(Uri uri) {
    return "text/plain";
  }

  @Override
  public Cursor query(Uri uri, String[] projection, String selection,
                      String[] selectionArgs, String sortOrder) {
    File f;
    try {
      f = fileFor(uri);
    } catch (FileNotFoundException e) {
      return null;
    }
    String[] cols = { OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE };
    MatrixCursor c = new MatrixCursor(cols, 1);
    c.addRow(new Object[] { f.getName(), f.length() });
    return c;
  }

  @Override
  public Uri insert(Uri uri, ContentValues values) {
    return null;
  }

  @Override
  public int delete(Uri uri, String selection, String[] selectionArgs) {
    return 0;
  }

  @Override
  public int update(Uri uri, ContentValues values, String selection,
                    String[] selectionArgs) {
    return 0;
  }
}
