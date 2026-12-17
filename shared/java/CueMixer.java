package com.xeo;

import java.io.*;
import java.nio.*;
import java.util.*;

/** Short 24 kHz mono clips mixed into one 48 kHz output. No allocations in the audio loop. */
final class CueMixer {
    static final int RATE=48000;
    static final float LOBBY_LEVEL=.30f;
    private static final int RAMP=RATE/100;
    private final Map<String,short[]> clips=new HashMap<>();
    private final ArrayList<Voice> voices=new ArrayList<>();
    private int sequence;
    private float gain=1, musicPosition;
    private static final class Voice {
        short[] pcm;
        int id,age;
        float volume,target,position,speed;
        boolean loop,transition,stopping,music;
        void stop(){target=0;stopping=true;}
    }
    void load(String name,InputStream input) throws IOException {
        // Both the bundled clips and compose.py use canonical PCM WAV.
        DataInputStream stream=new DataInputStream(input);
        byte[] header=new byte[44];
        stream.readFully(header);
        ByteBuffer h=ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
        int size=h.getInt(40);
        if(h.getInt(0)!=0x46464952 || h.getInt(8)!=0x45564157 || h.getInt(36)!=0x61746164 ||
                h.getShort(20)!=1 || h.getShort(22)!=1 || h.getInt(24)!=24000 || h.getShort(34)!=16 ||
                size<4 || size>2_000_000 || (size&1)!=0)throw new IOException("Invalid PCM "+name);
        short[] samples=new short[size/2];
        byte[] bytes=new byte[size];
        stream.readFully(bytes);
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples);
        clips.put(name,samples);
    }
    synchronized int play(String name,float level,float pitch,boolean loop){
        short[] pcm=clips.get(name);
        if(pcm==null)return 0;
        // Coalesce duplicate collisions within one video frame. Keep navigation responsive.
        for(int i=voices.size()-1;i>=0;i--){
            Voice v=voices.get(i);
            if(v.pcm==pcm && !v.stopping && (loop || v.age<RATE/40)){
                v.target=Math.max(level,v.target);
                return v.id;
            }
        }
        if(voices.size()>=16){
            for(Voice old:voices)if(!old.loop && !old.stopping){old.stop();break;}
            if(voices.size()>=24)return 0;
        }
        Voice v=new Voice();
        v.id=++sequence;
        v.pcm=pcm;
        v.loop=loop;
        v.music=loop && name.equals("lobby");
        if(v.music)v.position=musicPosition;
        v.target=level;
        v.speed=Math.max(.5f,Math.min(2,pitch))*.5f;
        v.transition=name.equals("launch") || name.equals("back");
        voices.add(v);
        return v.id;
    }
    synchronized void volume(int id,float level){
        for(Voice v:voices)if(id==v.id && !v.stopping)v.target=level;
    }
    synchronized void stop(int id){
        for(Voice v:voices)if(id==v.id)v.stop();
    }
    synchronized void fadeEffects(){
        for(Voice v:voices)if(!v.music)v.stop();
    }
    synchronized void fade(boolean allowTransition){
        for(Voice v:voices)if(!allowTransition || !v.transition || v.loop)v.stop();
    }
    synchronized void discard(){voices.clear();gain=1;}
    synchronized boolean busy(){return !voices.isEmpty();}
    synchronized void mix(short[] output,float[] sum){
        Arrays.fill(sum,0);
        for(int j=voices.size()-1;j>=0;j--){
            Voice v=voices.get(j);
            short[] pcm=v.pcm;
            // A music bed ramps in over 750 ms and out over 120 ms at its nominal level.
            float ramp=v.music?LOBBY_LEVEL/(v.stopping?RATE*.12f:RATE*.75f):1f/RAMP;
            for(int i=0;i<output.length;i++){
                int p=(int)v.position;
                int q=p+1<pcm.length?p+1:v.loop?0:p;
                float sample=pcm[p]+(pcm[q]-pcm[p])*(v.position-p);
                v.volume+=Math.max(-ramp,Math.min(ramp,v.target-v.volume));
                sum[i]+=sample*v.volume;
                v.position+=v.speed;
                v.age++;
                if(v.position>=pcm.length && v.loop)v.position-=pcm.length;
                if(v.position>=pcm.length || (v.stopping && v.volume<=0)){
                    voices.remove(j);
                    break;
                }
            }
            if(v.music && !v.stopping)musicPosition=v.position;
        }
        // Limit the combined signal with fast attack and a gradual release, leaving 2 dB headroom.
        for(int i=0;i<output.length;i++){
            float x=sum[i]*.78f;
            gain=Math.min(1f,gain+.00008f);
            if(Math.abs(x)*gain>25800)gain=25800/Math.abs(x);
            output[i]=(short)(x*gain);
        }
    }
}
