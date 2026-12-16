package com.xeo;

import android.content.res.AssetManager;
import android.media.*;
import android.os.Build;
import android.os.Process;
import android.util.Log;
import java.io.*;

/** One foreground track keeps the output path warm between short cues. */
final class GameAudio implements Runnable {
    final CueMixer mixer=new CueMixer();
    private volatile boolean foreground,closed;
    private final String packageName;
    GameAudio(AssetManager assets,String extra,String packageName){
        this.packageName=packageName;
        for(String key:("move row ok launch back brand pop miss win beat "+extra).trim().split(" +")){
            try(InputStream file=assets.open(key+".wav")){mixer.load(key,file);}
            catch(IOException e){Log.e("XeoAudio","Cannot load "+key,e);}
        }
        new Thread(this,"XeoAudio").start();
    }
    synchronized void resume(){foreground=true;notifyAll();}
    synchronized void pause(){mixer.fade(true);foreground=false;notifyAll();}
    synchronized void close(){closed=true;notifyAll();}
    private static AudioTrack open(){
        int channel=AudioFormat.CHANNEL_OUT_MONO,format=AudioFormat.ENCODING_PCM_16BIT;
        int min=AudioTrack.getMinBufferSize(CueMixer.RATE,channel,format);
        return new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(new AudioFormat.Builder().setChannelMask(channel)
                        .setEncoding(format).setSampleRate(CueMixer.RATE).build())
                .setBufferSizeInBytes(Math.max(min,CueMixer.RATE/5)).build();
    }
    @Override public void run(){
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
        short[] block=new short[480];
        float[] sum=new float[block.length];
        while(true){
            synchronized(this){
                while(!foreground && !closed && !mixer.busy()){
                    try{wait();}catch(InterruptedException e){return;}
                }
                if(closed && !mixer.busy())return;
            }
            AudioTrack track=null;
            int frames=0,peak=0;
            try{
                track=open();
                // A2DP advertises a large transport latency. Avoid queuing another
                // full transport buffer ahead of every short game event.
                int size=track.setBufferSizeInFrames(CueMixer.RATE/10);
                if(size<=0)size=track.getBufferSizeInFrames();
                if(Build.VERSION.SDK_INT>=31)track.setStartThresholdInFrames(size);
                int primed=track.write(new short[size],0,size,AudioTrack.WRITE_NON_BLOCKING);
                if(primed<0)throw new IllegalStateException("AudioTrack prime "+primed);
                frames=primed;
                track.play();
                while((foreground && !closed) || mixer.busy()){
                    mixer.mix(block,sum);
                    for(short sample:block)peak=Math.max(peak,Math.abs((int)sample));
                    for(int p=0;p<block.length;){
                        int n=track.write(block,p,block.length-p,AudioTrack.WRITE_BLOCKING);
                        if(n<=0)throw new IllegalStateException("AudioTrack write "+n);
                        p+=n;
                        frames+=n;
                    }
                }
                AudioDeviceInfo route=track.getRoutedDevice();
                int underruns=track.getUnderrunCount();
                // Streaming stop drains the queued tail. Leaving play() running
                // on an intentionally empty queue would count a false underrun.
                track.stop();
                Log.i("XeoAudio",packageName+" frames="+frames+" peak="+peak+" underruns="+underruns+
                        " queueMs="+size/48+" route="+(route==null?"unknown":route.getType()));
                android.os.SystemClock.sleep(size/48+20);
            }catch(RuntimeException failure){
                Log.w("XeoAudio","Output unavailable",failure);
                if(closed)return;
                if(!foreground)mixer.discard();
                android.os.SystemClock.sleep(200);
            }finally{if(track!=null)track.release();}
        }
    }
}
