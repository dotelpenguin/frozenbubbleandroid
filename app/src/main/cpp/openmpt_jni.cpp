/*
 * The MOD / XM / IT / S3M (and ~50 more tracker formats) music player
 * for com.peculiargames.andmodplug.PlayerThread, on libopenmpt's C API.
 *
 * Replaces the old andmodplug JNI stubs on libmodplug (unmaintained).
 * The Java method names stay the same ("ModPlug_...") so PlayerThread
 * changes little; the pattern / tempo setters the game never used are
 * gone.  One song at a time, as before: PlayerThread makes every call
 * holding its native lock (sRDlock), so no locking is needed here.
 *
 * libopenmpt is BSD-3-Clause (see libopenmpt/LICENSE).
 */
#include <jni.h>
#include <stdint.h>
#include <string.h>
#include <string>
#include <vector>
#include <algorithm>

#include "libopenmpt/libopenmpt.h"

#ifdef __ANDROID__
#include <android/log.h>
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, "FBMusic", __VA_ARGS__)
#else
#include <stdio.h>
#define LOGI(...) do { fprintf(stderr, __VA_ARGS__); fputc('\n', stderr); } while (0)
#endif

namespace {

openmpt_module *gModule      = nullptr;
int32_t         gRate        = 44100;
/* How often the song repeats: -1 forever (the default), 0 play once. */
int32_t         gLoopCount   = -1;
int32_t         gLastPattern = -1;
std::vector<int16_t> gBuffer;
/* Gain for 4-channel songs, in millibels (see ModPlug_JLoad). */
const int32_t FOUR_CHANNEL_GAIN_MB = -350;

void unload() {
  if (gModule != nullptr) {
    openmpt_module_destroy(gModule);
    gModule = nullptr;
  }
  gLastPattern = -1;
}

/*
 * A Java string from libopenmpt's UTF-8 (decoded here: JNI's
 * NewStringUTF wants "modified" UTF-8 and can abort on other input,
 * and song titles come from the player's own files).
 */
jstring javaString(JNIEnv *env, const char *utf8) {
  std::u16string out;
  const unsigned char *s = reinterpret_cast<const unsigned char *>(utf8);
  while (s && *s) {
    uint32_t c = *s++;
    int more = 0;
    if (c >= 0xF0)      { c &= 0x07; more = 3; }
    else if (c >= 0xE0) { c &= 0x0F; more = 2; }
    else if (c >= 0xC0) { c &= 0x1F; more = 1; }
    else if (c >= 0x80) { c = 0xFFFD; }
    for (; more > 0; more--) {
      if ((*s & 0xC0) != 0x80) { c = 0xFFFD; break; }
      c = (c << 6) | (*s++ & 0x3F);
    }
    if (c > 0x10FFFF) {
      c = 0xFFFD;
    }
    if (c >= 0x10000) {
      c -= 0x10000;
      out.push_back(static_cast<char16_t>(0xD800 + (c >> 10)));
      out.push_back(static_cast<char16_t>(0xDC00 + (c & 0x3FF)));
    }
    else {
      out.push_back(static_cast<char16_t>(c));
    }
  }
  return env->NewString(reinterpret_cast<const jchar *>(out.data()),
                        static_cast<jsize>(out.size()));
}

}  // namespace

extern "C" {

/* Set the output sample rate (the AudioTrack's). */
JNIEXPORT jboolean JNICALL
Java_com_peculiargames_andmodplug_PlayerThread_ModPlug_1Init(
    JNIEnv *, jobject, jint rate) {
  gRate = (rate > 0) ? rate : 44100;
  LOGI("libopenmpt %s at %d Hz",
       openmpt_get_library_version() ? "ready" : "?", (int) gRate);
  return JNI_TRUE;
}

/* Load a song (replacing any loaded one). */
JNIEXPORT jboolean JNICALL
Java_com_peculiargames_andmodplug_PlayerThread_ModPlug_1JLoad(
    JNIEnv *env, jobject, jbyteArray data, jint size) {
  unload();
  if ((data == nullptr) || (size <= 0) ||
      (size > env->GetArrayLength(data))) {
    return JNI_FALSE;
  }
  jbyte *bytes = env->GetByteArrayElements(data, nullptr);
  if (bytes == nullptr) {
    return JNI_FALSE;
  }
  int error = 0;
  /* libopenmpt reads the whole song in here; it keeps no pointer to
   * the data, so the Java array can be released straight after. */
  gModule = openmpt_module_create_from_memory2(
      bytes, static_cast<size_t>(size),
      openmpt_log_func_silent, nullptr,
      openmpt_error_func_ignore, nullptr,
      &error, nullptr, nullptr);
  env->ReleaseByteArrayElements(data, bytes, JNI_ABORT);
  if (gModule == nullptr) {
    LOGI("not a song libopenmpt can play (error %d)", error);
    return JNI_FALSE;
  }
  openmpt_module_set_repeat_count(gModule, gLoopCount);
  /*
   * libopenmpt gives 4-channel (Amiga) MODs less headroom than
   * libmodplug did: measured on the built-in songs they came out
   * 3.2-3.7 dB louder (After the Rain clipped), while 8-channel MODs,
   * XM and IT were within about 2.5 dB.  Bring them back to the level
   * players know.
   */
  if (openmpt_module_get_num_channels(gModule) <= 4) {
    openmpt_module_set_render_param(gModule,
        OPENMPT_MODULE_RENDER_MASTERGAIN_MILLIBEL, FOUR_CHANNEL_GAIN_MB);
  }
  return JNI_TRUE;
}

/*
 * Fill sndbuffer with datasize 16-bit samples (stereo, interleaved).
 * Returns datasize, or 0 once a song played to its end (loop count 0);
 * any part not rendered is silence.
 */
JNIEXPORT jint JNICALL
Java_com_peculiargames_andmodplug_PlayerThread_ModPlug_1JGetSoundData(
    JNIEnv *env, jobject, jshortArray sndbuffer, jint datasize) {
  if ((gModule == nullptr) || (sndbuffer == nullptr) || (datasize <= 0)) {
    return 0;
  }
  datasize = (jint) std::min<jsize>(datasize, env->GetArrayLength(sndbuffer));
  size_t frames = static_cast<size_t>(datasize) / 2;
  if (gBuffer.size() < frames * 2) {
    gBuffer.resize(frames * 2);
  }
  size_t done = 0;
  while (done < frames) {
    size_t got = openmpt_module_read_interleaved_stereo(
        gModule, gRate, frames - done, gBuffer.data() + (done * 2));
    if (got == 0) {
      break;   /* the end (only when not looping forever) */
    }
    done += got;
  }
  if (done < frames) {
    memset(gBuffer.data() + (done * 2), 0, (frames - done) * 2 * sizeof(int16_t));
  }
  env->SetShortArrayRegion(sndbuffer, 0, (jsize) (frames * 2),
                           reinterpret_cast<const jshort *>(gBuffer.data()));
  return (done > 0) ? (jint) (frames * 2) : 0;
}

/* The song's title (may be empty), or null with no song. */
JNIEXPORT jstring JNICALL
Java_com_peculiargames_andmodplug_PlayerThread_ModPlug_1JGetName(
    JNIEnv *env, jobject) {
  if (gModule == nullptr) {
    return nullptr;
  }
  const char *title = openmpt_module_get_metadata(gModule, "title");
  jstring result = javaString(env, title ? title : "");
  openmpt_free_string(title);
  return result;
}

JNIEXPORT jint JNICALL
Java_com_peculiargames_andmodplug_PlayerThread_ModPlug_1JNumChannels(
    JNIEnv *, jobject) {
  return (gModule != nullptr) ? openmpt_module_get_num_channels(gModule) : 0;
}

JNIEXPORT jboolean JNICALL
Java_com_peculiargames_andmodplug_PlayerThread_ModPlug_1JUnload(
    JNIEnv *, jobject) {
  unload();
  return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL
Java_com_peculiargames_andmodplug_PlayerThread_ModPlug_1CloseDown(
    JNIEnv *, jobject) {
  unload();
  std::vector<int16_t>().swap(gBuffer);
  return JNI_TRUE;
}

/* -1: loop forever; 0: play once; n: n extra times.  For this song and
 * the next ones. */
JNIEXPORT void JNICALL
Java_com_peculiargames_andmodplug_PlayerThread_ModPlug_1SetLoopCount(
    JNIEnv *, jobject, jint loopcount) {
  gLoopCount = (loopcount < 0) ? -1 : loopcount;
  if (gModule != nullptr) {
    openmpt_module_set_repeat_count(gModule, gLoopCount);
  }
}

/*
 * Position and length in milliseconds.  PlayerThread spots a song's end
 * (and its loop back to the start) when the position goes back or
 * reaches the length.
 */
JNIEXPORT jint JNICALL
Java_com_peculiargames_andmodplug_PlayerThread_ModPlug_1GetCurrentPos(
    JNIEnv *, jobject) {
  return (gModule != nullptr)
      ? (jint) (openmpt_module_get_position_seconds(gModule) * 1000.0) : 0;
}

JNIEXPORT jint JNICALL
Java_com_peculiargames_andmodplug_PlayerThread_ModPlug_1GetMaxPos(
    JNIEnv *, jobject) {
  return (gModule != nullptr)
      ? (jint) (openmpt_module_get_duration_seconds(gModule) * 1000.0) : 0;
}

JNIEXPORT jint JNICALL
Java_com_peculiargames_andmodplug_PlayerThread_ModPlug_1GetCurrentOrder(
    JNIEnv *, jobject) {
  return (gModule != nullptr) ? openmpt_module_get_current_order(gModule) : 0;
}

JNIEXPORT jint JNICALL
Java_com_peculiargames_andmodplug_PlayerThread_ModPlug_1GetCurrentPattern(
    JNIEnv *, jobject) {
  return (gModule != nullptr) ? openmpt_module_get_current_pattern(gModule) : 0;
}

JNIEXPORT jint JNICALL
Java_com_peculiargames_andmodplug_PlayerThread_ModPlug_1GetCurrentRow(
    JNIEnv *, jobject) {
  return (gModule != nullptr) ? openmpt_module_get_current_row(gModule) : 0;
}

/* Whether the playing pattern changed since the last call. */
JNIEXPORT jboolean JNICALL
Java_com_peculiargames_andmodplug_PlayerThread_ModPlug_1CheckPatternChange(
    JNIEnv *, jobject) {
  if (gModule == nullptr) {
    return JNI_FALSE;
  }
  int32_t now = openmpt_module_get_current_pattern(gModule);
  bool changed = (gLastPattern >= 0) && (now != gLastPattern);
  gLastPattern = now;
  return changed ? JNI_TRUE : JNI_FALSE;
}

/*
 * The file extensions libopenmpt can play, separated by ';'
 * ("mod;s3m;xm;it;...").  CustomMusic lists music folder files by these.
 */
JNIEXPORT jstring JNICALL
Java_com_peculiargames_andmodplug_PlayerThread_ModPlug_1SupportedExtensions(
    JNIEnv *env, jclass) {
  const char *ext = openmpt_get_supported_extensions();
  jstring result = javaString(env, ext ? ext : "");
  openmpt_free_string(ext);
  return result;
}

}  // extern "C"
