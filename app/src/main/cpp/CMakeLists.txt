# The game's music: libopenmpt (MOD, XM, IT, S3M and ~65 other tracker
# formats) and AdPlug (AdLib .ROL songs), with their JNI for
# com.peculiargames.andmodplug.PlayerThread.  Java loads this with
# System.loadLibrary("fbmusic").
cmake_minimum_required(VERSION 3.22.1)
project(fbmusic C CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
# The static libraries below go into a shared one.
set(CMAKE_POSITION_INDEPENDENT_CODE ON)

# libopenmpt 0.8.9 (BSD-3-Clause), from libopenmpt-0.8.9 on
# https://github.com/OpenMPT/openmpt; see libopenmpt/README-FB.md.  The
# file list is its build/android_ndk/Android.mk.  Built without mpg123,
# Ogg / Vorbis and minimp3 / stb_vorbis, so it decodes no MP3 or Vorbis
# (MO3 songs with compressed samples don't load; CustomMusic doesn't
# list .mo3).  zlib comes with the NDK.
add_library(openmpt STATIC
    libopenmpt/common/ComponentManager.cpp
    libopenmpt/common/Logging.cpp
    libopenmpt/common/mptFileType.cpp
    libopenmpt/common/mptPathString.cpp
    libopenmpt/common/mptRandom.cpp
    libopenmpt/common/mptStringBuffer.cpp
    libopenmpt/common/mptTime.cpp
    libopenmpt/common/Profiler.cpp
    libopenmpt/common/serialization_utils.cpp
    libopenmpt/common/version.cpp
    libopenmpt/libopenmpt/libopenmpt_c.cpp
    libopenmpt/libopenmpt/libopenmpt_cxx.cpp
    libopenmpt/libopenmpt/libopenmpt_impl.cpp
    libopenmpt/libopenmpt/libopenmpt_ext_impl.cpp
    libopenmpt/soundlib/AudioCriticalSection.cpp
    libopenmpt/soundlib/ContainerMMCMP.cpp
    libopenmpt/soundlib/ContainerPP20.cpp
    libopenmpt/soundlib/ContainerUMX.cpp
    libopenmpt/soundlib/ContainerXPK.cpp
    libopenmpt/soundlib/Dlsbank.cpp
    libopenmpt/soundlib/Fastmix.cpp
    libopenmpt/soundlib/InstrumentExtensions.cpp
    libopenmpt/soundlib/InstrumentSynth.cpp
    libopenmpt/soundlib/ITCompression.cpp
    libopenmpt/soundlib/ITTools.cpp
    libopenmpt/soundlib/Load_667.cpp
    libopenmpt/soundlib/Load_669.cpp
    libopenmpt/soundlib/Load_amf.cpp
    libopenmpt/soundlib/Load_ams.cpp
    libopenmpt/soundlib/Load_c67.cpp
    libopenmpt/soundlib/Load_cba.cpp
    libopenmpt/soundlib/Load_dbm.cpp
    libopenmpt/soundlib/Load_digi.cpp
    libopenmpt/soundlib/Load_dmf.cpp
    libopenmpt/soundlib/Load_dsm.cpp
    libopenmpt/soundlib/Load_dsym.cpp
    libopenmpt/soundlib/Load_dtm.cpp
    libopenmpt/soundlib/Load_etx.cpp
    libopenmpt/soundlib/Load_far.cpp
    libopenmpt/soundlib/Load_fc.cpp
    libopenmpt/soundlib/Load_fmt.cpp
    libopenmpt/soundlib/Load_ftm.cpp
    libopenmpt/soundlib/Load_gdm.cpp
    libopenmpt/soundlib/Load_gmc.cpp
    libopenmpt/soundlib/Load_gt2.cpp
    libopenmpt/soundlib/Load_ice.cpp
    libopenmpt/soundlib/Load_imf.cpp
    libopenmpt/soundlib/Load_ims.cpp
    libopenmpt/soundlib/Load_it.cpp
    libopenmpt/soundlib/Load_itp.cpp
    libopenmpt/soundlib/load_j2b.cpp
    libopenmpt/soundlib/Load_kris.cpp
    libopenmpt/soundlib/Load_mdl.cpp
    libopenmpt/soundlib/Load_med.cpp
    libopenmpt/soundlib/Load_mid.cpp
    libopenmpt/soundlib/Load_mo3.cpp
    libopenmpt/soundlib/Load_mod.cpp
    libopenmpt/soundlib/Load_mt2.cpp
    libopenmpt/soundlib/Load_mtm.cpp
    libopenmpt/soundlib/Load_mus_km.cpp
    libopenmpt/soundlib/Load_okt.cpp
    libopenmpt/soundlib/Load_plm.cpp
    libopenmpt/soundlib/Load_psm.cpp
    libopenmpt/soundlib/Load_pt36.cpp
    libopenmpt/soundlib/Load_ptm.cpp
    libopenmpt/soundlib/Load_puma.cpp
    libopenmpt/soundlib/Load_rtm.cpp
    libopenmpt/soundlib/Load_s3m.cpp
    libopenmpt/soundlib/Load_sfx.cpp
    libopenmpt/soundlib/Load_stk.cpp
    libopenmpt/soundlib/Load_stm.cpp
    libopenmpt/soundlib/Load_stp.cpp
    libopenmpt/soundlib/Load_symmod.cpp
    libopenmpt/soundlib/Load_tcb.cpp
    libopenmpt/soundlib/Load_uax.cpp
    libopenmpt/soundlib/Load_ult.cpp
    libopenmpt/soundlib/Load_unic.cpp
    libopenmpt/soundlib/Load_wav.cpp
    libopenmpt/soundlib/Load_xm.cpp
    libopenmpt/soundlib/Load_xmf.cpp
    libopenmpt/soundlib/Message.cpp
    libopenmpt/soundlib/MIDIEvents.cpp
    libopenmpt/soundlib/MIDIMacroParser.cpp
    libopenmpt/soundlib/MIDIMacros.cpp
    libopenmpt/soundlib/MixerLoops.cpp
    libopenmpt/soundlib/MixerSettings.cpp
    libopenmpt/soundlib/MixFuncTable.cpp
    libopenmpt/soundlib/ModChannel.cpp
    libopenmpt/soundlib/modcommand.cpp
    libopenmpt/soundlib/ModInstrument.cpp
    libopenmpt/soundlib/ModSample.cpp
    libopenmpt/soundlib/ModSequence.cpp
    libopenmpt/soundlib/modsmp_ctrl.cpp
    libopenmpt/soundlib/mod_specifications.cpp
    libopenmpt/soundlib/MODTools.cpp
    libopenmpt/soundlib/MPEGFrame.cpp
    libopenmpt/soundlib/OggStream.cpp
    libopenmpt/soundlib/OPL.cpp
    libopenmpt/soundlib/Paula.cpp
    libopenmpt/soundlib/patternContainer.cpp
    libopenmpt/soundlib/pattern.cpp
    libopenmpt/soundlib/PlaybackTest.cpp
    libopenmpt/soundlib/PlayState.cpp
    libopenmpt/soundlib/RowVisitor.cpp
    libopenmpt/soundlib/S3MTools.cpp
    libopenmpt/soundlib/SampleFormats.cpp
    libopenmpt/soundlib/SampleFormatBRR.cpp
    libopenmpt/soundlib/SampleFormatFLAC.cpp
    libopenmpt/soundlib/SampleFormatMediaFoundation.cpp
    libopenmpt/soundlib/SampleFormatMP3.cpp
    libopenmpt/soundlib/SampleFormatOpus.cpp
    libopenmpt/soundlib/SampleFormatSFZ.cpp
    libopenmpt/soundlib/SampleFormatVorbis.cpp
    libopenmpt/soundlib/SampleIO.cpp
    libopenmpt/soundlib/Sndfile.cpp
    libopenmpt/soundlib/Snd_flt.cpp
    libopenmpt/soundlib/Snd_fx.cpp
    libopenmpt/soundlib/Sndmix.cpp
    libopenmpt/soundlib/SoundFilePlayConfig.cpp
    libopenmpt/soundlib/UMXTools.cpp
    libopenmpt/soundlib/UpgradeModule.cpp
    libopenmpt/soundlib/Tables.cpp
    libopenmpt/soundlib/Tagging.cpp
    libopenmpt/soundlib/TinyFFT.cpp
    libopenmpt/soundlib/tuningCollection.cpp
    libopenmpt/soundlib/tuning.cpp
    libopenmpt/soundlib/WAVTools.cpp
    libopenmpt/soundlib/WindowedFIR.cpp
    libopenmpt/soundlib/XMTools.cpp
    libopenmpt/soundlib/plugins/DigiBoosterEcho.cpp
    libopenmpt/soundlib/plugins/dmo/DMOPlugin.cpp
    libopenmpt/soundlib/plugins/dmo/DMOUtils.cpp
    libopenmpt/soundlib/plugins/dmo/Chorus.cpp
    libopenmpt/soundlib/plugins/dmo/Compressor.cpp
    libopenmpt/soundlib/plugins/dmo/Distortion.cpp
    libopenmpt/soundlib/plugins/dmo/Echo.cpp
    libopenmpt/soundlib/plugins/dmo/Flanger.cpp
    libopenmpt/soundlib/plugins/dmo/Gargle.cpp
    libopenmpt/soundlib/plugins/dmo/I3DL2Reverb.cpp
    libopenmpt/soundlib/plugins/dmo/ParamEq.cpp
    libopenmpt/soundlib/plugins/dmo/WavesReverb.cpp
    libopenmpt/soundlib/plugins/LFOPlugin.cpp
    libopenmpt/soundlib/plugins/PluginManager.cpp
    libopenmpt/soundlib/plugins/PlugInterface.cpp
    libopenmpt/soundlib/plugins/SymMODEcho.cpp
    libopenmpt/sounddsp/AGC.cpp
    libopenmpt/sounddsp/DSP.cpp
    libopenmpt/sounddsp/EQ.cpp
    libopenmpt/sounddsp/Reverb.cpp
)
target_include_directories(openmpt PUBLIC
    ${CMAKE_CURRENT_SOURCE_DIR}/libopenmpt
    ${CMAKE_CURRENT_SOURCE_DIR}/libopenmpt/src
    ${CMAKE_CURRENT_SOURCE_DIR}/libopenmpt/common
)
target_compile_definitions(openmpt PRIVATE LIBOPENMPT_BUILD MPT_WITH_ZLIB)
# Always optimized, also in debug builds: the mixer runs in real time.
target_compile_options(openmpt PRIVATE -O2 -fexceptions -frtti
    -fvisibility=hidden -w)

# AdLib music (.ROL songs with a .BNK instrument bank) from the player's
# music folder: AdPlug's ROL player, the Nuked OPL3 FM chip emulator and
# the parts of libbinio they use (all LGPL 2.1; see adplug/README.md).
add_library(adlib STATIC
    adlib_engine.cpp
    adplug/rol.cpp adplug/composer.cpp adplug/player.cpp
    adplug/nemuopl.cpp adplug/nukedopl.c
    adplug/binio.cpp adplug/binstr.cpp
)
target_include_directories(adlib PUBLIC ${CMAKE_CURRENT_SOURCE_DIR}/adplug)
# AdPlug spells strcasecmp the Windows way.
target_compile_definitions(adlib PRIVATE stricmp=strcasecmp)
# Always optimized, also in debug builds: the FM chip emulation runs in
# real time and stutters when built without optimization.
target_compile_options(adlib PRIVATE -w -include strings.h -O2
    $<$<COMPILE_LANGUAGE:CXX>:-fexceptions>)

add_library(fbmusic SHARED
    openmpt_jni.cpp
    adlib_jni.cpp
)
target_include_directories(fbmusic PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})
target_link_libraries(fbmusic PRIVATE openmpt adlib z log)
