# libopenmpt for Frozen Bubble HD

The game's music engine (tracker songs: MOD, XM, IT, S3M and the other
formats libopenmpt plays), replacing libmodplug in 1.6.

- Version: **libopenmpt 0.8.9** (2026-08-19), tag `libopenmpt-0.8.9`,
  commit `5d605f5bd6944931fad9266947dad953017ed9b0` of
  https://github.com/OpenMPT/openmpt (the OpenMPT project's GitHub
  mirror).  Licence: BSD-3-Clause (`LICENSE`).
- Copied unchanged: `common/`, `soundlib/`, `sounddsp/`, `src/`, the
  top-level files of `libopenmpt/`, `build/svn_version/svn_version.h`
  (included by `common/version.cpp`), and `LICENSE`.  Left out: the
  tracker (`mptrack/`), the player apps, plugins for other players,
  tests, and `include/` (third-party code we don't build: mpg123,
  Vorbis, minimp3, stb_vorbis, ...).
- Built by `../CMakeLists.txt` with the file list of libopenmpt's own
  `build/android_ndk/Android.mk`, defines `LIBOPENMPT_BUILD` and
  `MPT_WITH_ZLIB` (zlib from the NDK).  No MP3 or Vorbis decoding.
- Our JNI is `../openmpt_jni.cpp` (libopenmpt's C API).

## Updating

libopenmpt publishes security fixes often
(https://lib.openmpt.org/libopenmpt/).  To update: clone the new
`libopenmpt-x.y.z` tag, replace the folders and files above, compare
its `build/android_ndk/Android.mk` file list with `../CMakeLists.txt`,
update the version here, build, and listen through the built-in songs.
