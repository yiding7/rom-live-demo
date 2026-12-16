package com.xeo;

import java.nio.file.*;
import java.io.*;

public final class CueMixerTest {
    private static final CueMixer mixer=new CueMixer();
    private static final short[] pcm=new short[480];
    private static final float[] sum=new float[pcm.length];
    private static int peak;
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static void render(int blocks){
        while(blocks-->0){
            mixer.mix(pcm,sum);
            for(short s:pcm)peak=Math.max(peak,Math.abs((int)s));
        }
    }
    public static void main(String[] args)throws IOException{
        for(String folder:args){
            try(DirectoryStream<Path> list=Files.newDirectoryStream(Path.of(folder),"*.wav")){
                for(Path path:list){
                    String name=path.getFileName().toString().replace(".wav","");
                    try(InputStream in=Files.newInputStream(path)){mixer.load(name,in);}
                    peak=0;
                    check(mixer.play(name,1,1,false)>0,name);
                    render(400);
                    check(!mixer.busy() && peak>3000 && peak<=25800,"peak "+name+" "+peak);
                }
            }
        }
        int roll=mixer.play("roll",.5f,.84f,true);
        render(800);
        check(mixer.busy(),"loop");
        mixer.stop(roll);
        render(2);
        check(!mixer.busy() && pcm[479]==0,"fade to silence");
        peak=0;
        int move=mixer.play("move",1,1,false);
        check(move==mixer.play("move",1,1,false),"duplicate");
        for(int i=0;i<20;i++){
            for(String key:new String[]{"pins","rim","swish","clack","bounce","move","ok","row"})
                check(mixer.play(key,1,1,false)>0,"drop "+key);
            render(6);
        }
        check(peak<=25800 && peak>=22000,"mix peak "+peak);
        mixer.fade(false);
        render(3);
        check(!mixer.busy(),"no stale voices");
        mixer.play("launch",.74f,1,false);
        mixer.fade(true);
        render(10);
        check(mixer.busy(),"launch tail");
        render(100);
        check(!mixer.busy(),"transition drain");
        System.out.println("PASS UI + 11 recorded cues, loop fade, 160 rapid triggers, launch tail, peak="+peak);
    }
}
