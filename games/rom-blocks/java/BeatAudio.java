package com.xeo;

import android.media.*;

/** Original four-on-the-floor loop. Synthesized in memory, with no music file and no microphone. */
final class BeatAudio implements Runnable {
    static final int RATE=48000;
    private static final float[] ROOT=hz(48,44,51,46);
    volatile boolean closed,held=true,available;
    volatile float bpm=116;
    volatile int slam,blip;
    volatile long clock;
    private final Thread thread=new Thread(this,"RomBlocksBeat");
    BeatAudio(){thread.setDaemon(true); thread.start();}
    void hold(boolean value){held=value;}
    void rewind(){clock=0; slam=blip=0;}
    void slam(){slam=RATE/2;}
    void blip(){blip=RATE/10;}
    float seconds(){return clock/(float)RATE;}
    float pulse(){
        float beat=60f/Math.max(30f,bpm);
        float frac=seconds()/beat;
        frac-=(float)Math.floor(frac);
        return (float)Math.exp(-frac*8);
    }
    int lamp(){
        float beat=60f/Math.max(30f,bpm);
        return (int)Math.floor(seconds()/beat)&3;
    }
    void close(){closed=true; thread.interrupt();}
    private static float[] hz(float... midi){
        float[] out=new float[midi.length];
        for(int i=0;i<midi.length;i++) out[i]=440f*(float)Math.pow(2,(midi[i]-69)/12f);
        return out;
    }
    @Override public void run(){
        AudioTrack track=null;
        try{
            int bytes=RATE/50*2;
            track=new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(Math.max(bytes*4,AudioTrack.getMinBufferSize(RATE,
                    AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT)))
                .setTransferMode(AudioTrack.MODE_STREAM).build();
            track.play();
            available=true;
            short[] block=new short[RATE/50];
            double kickPhase=0, bassPhase=0;
            long noise=1;
            int lastBeat=-1;
            while(!closed){
                float tempo=Math.max(30f,bpm);
                boolean quiet=held;
                for(int i=0;i<block.length;i++){
                    float sample=0;
                    if(!quiet){
                        double t=clock/(double)RATE;
                        double beatDur=60.0/tempo;
                        double pos=t/beatDur;
                        int beat=(int)Math.floor(pos);
                        double frac=pos-beat;
                        if(beat!=lastBeat){kickPhase=0; lastBeat=beat;}
                        if(frac<0.09){
                            double env=Math.exp(-frac*42);
                            double freq=48+110*Math.exp(-frac*28);
                            kickPhase+=Math.PI*2*freq/RATE;
                            sample+=(float)(Math.sin(kickPhase)*env*0.72);
                        }
                        if(Math.abs(frac-0.5)<0.012){
                            noise=noise*1103515245L+12345L;
                            sample+=(noise&256)==0?0.16f:-0.16f;
                        }
                        if(frac>0.48 && frac<0.82){
                            float root=ROOT[(beat/4)&3];
                            bassPhase+=Math.PI*2*root/RATE;
                            float env=(float)Math.sin((frac-0.48)/0.34*Math.PI);
                            sample+=(float)Math.sin(bassPhase)*0.16f*env;
                        }
                        int hit=slam;
                        if(hit>0){
                            float u=1-hit/(float)(RATE/2);
                            sample+=(float)Math.sin(u*70)* (float)Math.exp(-u*6)*0.9f;
                            noise=noise*1664525L+1013904223L;
                            sample+=((noise&255)-128)/255f*(float)Math.exp(-u*9)*0.35f;
                            slam=hit-1;
                        }
                        int pip=blip;
                        if(pip>0){
                            float u=1-pip/(float)(RATE/10);
                            sample+=(float)Math.sin(u*90)* (1-u)*0.22f;
                            blip=pip-1;
                        }
                        clock++;
                    }
                    int mixed=Math.max(-32767,Math.min(32767,(int)(sample*28000)));
                    block[i]=(short)mixed;
                }
                int wrote=track.write(block,0,block.length);
                if(wrote<0) break;
            }
        }catch(RuntimeException ignored){
        }finally{
            available=false;
            if(track!=null){try{track.pause(); track.flush(); track.release();}catch(RuntimeException ignored){}}
        }
    }
}
