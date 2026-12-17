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
    private static void logo(){
        check(mixer.play("brand",1,1,false)>0,"logo");
        // Relative to the 250 ms cue in Shell.intro, in 10 ms blocks.
        peak=0;
        render(20);
        check(peak==0,"quiet until rotation");
        for(int turn=0;turn<2;turn++){
            peak=0;
            render(60);
            check(peak>2200 && peak<4300,"gentle sweep "+turn);
        }
        peak=0;
        render(46);
        check(peak>1500 && peak<4300 && !mixer.busy(),"ring fades before lobby");
    }
    private static void lobby(){
        peak=0;
        int id=mixer.play("lobby",CueMixer.LOBBY_LEVEL,1,true);
        check(id>0 && id==mixer.play("lobby",CueMixer.LOBBY_LEVEL,1,true),"single music voice");
        render(1);
        check(peak<200,"soft entrance");
        render(99);
        short[] first=pcm.clone();
        render(3900);
        int last=pcm[479];
        render(1);
        check(Math.abs(pcm[0]-last)<100,"continuous wrap");
        render(99);
        check(java.util.Arrays.equals(first,pcm) && peak>2300 && peak<4000,"40 s exact loop");
        mixer.play("ok",.74f,1,false);
        mixer.fadeEffects();
        render(40);
        check(mixer.busy(),"effects off preserves music");
        mixer.fade(true);
        render(15);
        check(!mixer.busy() && pcm[479]==0,"background drains music");
        id=mixer.play("lobby",CueMixer.LOBBY_LEVEL,1,true);
        render(3960);
        check(java.util.Arrays.equals(first,pcm),"resume from previous position");
        mixer.stop(id);
        render(15);
        check(!mixer.busy(),"music off");
        System.out.println("PASS lobby seamless loop, fade, resume and independent controls");
    }
    public static void main(String[] args)throws IOException{
        for(String folder:args){
            try(DirectoryStream<Path> list=Files.newDirectoryStream(Path.of(folder),"*.wav")){
                for(Path path:list){
                    String name=path.getFileName().toString().replace(".wav","");
                    try(InputStream in=Files.newInputStream(path)){mixer.load(name,in);}
                    if(name.equals("lobby"))continue;
                    peak=0;
                    check(mixer.play(name,1,1,false)>0,name);
                    render(400);
                    if(name.equals("move"))check(peak<3500,"soft move");
                    if(name.equals("row") || name.equals("ok"))check(peak<5000,"soft selection");
                    check(!mixer.busy() && peak>3000 && peak<=25800,"peak "+name+" "+peak);
                }
            }
        }
        logo();
        lobby();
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
