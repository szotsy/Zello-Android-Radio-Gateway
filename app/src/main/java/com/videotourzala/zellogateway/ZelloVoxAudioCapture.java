package com.videotourzala.zellogateway;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;

/** Physical wired-mic capture -> PCM16/48 kHz -> VirtuMic. No DSP. */
public final class ZelloVoxAudioCapture {
 public interface Listener { void onVoiceStarted(); void onVoiceStopped(); void onError(String message); }
 private static final int RATE=48000, CHUNK=480, PRE_ROLL=25, RMS_THRESHOLD=420;
 private static final long HANGOVER_MS=500L;
 private volatile boolean running; private Thread worker; private AudioRecord recorder;
 public synchronized void start(Context context,VirtuMicOutput output,Listener listener) {
  if(running)return;
  if(Build.VERSION.SDK_INT<33)throw new IllegalStateException("VirtuMic requires Android 13+.");
  if(context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)throw new SecurityException("RECORD_AUDIO permission is missing.");
  if(context.checkSelfPermission("android.permission.MODIFY_AUDIO_ROUTING")!=PackageManager.PERMISSION_GRANTED||context.checkSelfPermission("android.permission.CAPTURE_AUDIO_OUTPUT")!=PackageManager.PERMISSION_GRANTED)throw new SecurityException("VirtuMic privileged permissions missing: MODIFY_AUDIO_ROUTING and/or CAPTURE_AUDIO_OUTPUT. Grant through supported ADB/Shizuku setup first.");
  AudioManager manager=(AudioManager)context.getSystemService(Context.AUDIO_SERVICE); AudioDeviceInfo wired=null;
  if(manager!=null)for(AudioDeviceInfo d:manager.getDevices(AudioManager.GET_DEVICES_INPUTS))if(d.getType()==AudioDeviceInfo.TYPE_WIRED_HEADSET){wired=d;break;}
  if(wired==null)throw new IllegalStateException("Nem található vezetékes headset/jack mikrofonbemenet; a beépített mikrofont nem használom helyette.");
  AudioFormat fmt=new AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build();
  int min=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT); if(min<=0)throw new IllegalStateException("AudioRecord buffer size query failed: "+min);
  AudioRecord candidate=new AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.MIC).setAudioFormat(fmt).setBufferSizeInBytes(Math.max(min*2,CHUNK*8)).build();
  if(candidate.getState()!=AudioRecord.STATE_INITIALIZED){candidate.release();throw new IllegalStateException("AudioRecord initialization failed.");}
  if(!candidate.setPreferredDevice(wired)){candidate.release();throw new IllegalStateException("Android rejected wired-headset microphone route.");}
  recorder=candidate;running=true;worker=new Thread(()->loop(output,listener),"OG-Zello-Vox-Capture");worker.setPriority(Thread.MAX_PRIORITY);worker.start();
 }
 private void loop(VirtuMicOutput output,Listener listener) {
  short[] chunk=new short[CHUNK];short[][] history=new short[PRE_ROLL][CHUNK];int pos=0,filled=0;boolean voice=false;long lastVoice=0;
  try {
   recorder.startRecording();if(recorder.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException("AudioRecord did not start.");
   while(running) {
    int n=recorder.read(chunk,0,chunk.length,AudioRecord.READ_BLOCKING);if(n<0)throw new IllegalStateException("AudioRecord.read failed: "+n);if(n==0)continue;
    long energy=0;for(int i=0;i<n;i++)energy+=(long)chunk[i]*chunk[i];boolean detected=Math.sqrt((double)energy/n)>=RMS_THRESHOLD;long now=android.os.SystemClock.elapsedRealtime();
    if(!voice) {
     System.arraycopy(chunk,0,history[pos],0,n);if(n<CHUNK)java.util.Arrays.fill(history[pos],n,CHUNK,(short)0);pos=(pos+1)%PRE_ROLL;if(filled<PRE_ROLL)filled++;
     if(detected){voice=true;lastVoice=now;if(listener!=null)listener.onVoiceStarted();int first=(pos-filled+PRE_ROLL)%PRE_ROLL;for(int i=0;i<filled;i++)output.writePcm(history[(first+i)%PRE_ROLL],0,CHUNK);}
    } else {if(detected)lastVoice=now;output.writePcm(chunk,0,n);if(!detected&&now-lastVoice>=HANGOVER_MS){voice=false;pos=0;filled=0;if(listener!=null)listener.onVoiceStopped();}}
   }
  } catch(Exception e){if(listener!=null&&running)listener.onError(e.getClass().getSimpleName()+": "+e.getMessage());}
  finally {running=false;AudioRecord a=recorder;recorder=null;if(a!=null){try{if(a.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING)a.stop();}catch(Exception ignored){}try{a.release();}catch(Exception ignored){}}if(voice&&listener!=null)listener.onVoiceStopped();}
 }
 public synchronized void stop(){running=false;AudioRecord a=recorder;if(a!=null)try{a.stop();}catch(Exception ignored){}Thread t=worker;worker=null;if(t!=null&&t!=Thread.currentThread())try{t.join(1200L);}catch(InterruptedException e){Thread.currentThread().interrupt();}}
}