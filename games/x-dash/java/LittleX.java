package com.xeo;

import static com.xeo.Arena.*;

/** Right-handed model space. +Z is the face, Y=0 is the sole of each boot. */
final class LittleX {
    private static final int SHELL=0xfffff6eb, BOOT=0xff201a30;
    static void draw(Arena a,float x,float y,float z,float yaw,float scale,
                     float clock,float stride,float duck,float air,float lean,float idle){
        float step=(float)Math.sin(stride);
        float breath=.025f*(float)Math.sin(3.1*clock)*idle;
        float wave=idle*(float)Math.pow(Math.max(0,Math.sin(1.32*clock)),4);
        float bounce=breath+.065f*Math.abs(step)*(1-idle);
        float center=.99f+bounce-.47f*duck;
        float rock=idle*4*(float)Math.sin(2.2*clock)-lean*12;
        a.group(x,y,z,yaw,rock,scale);
        a.draw(BODY,-1,0,center,0,.73f,.80f-.29f*duck,.69f,SHELL,0,0);
        // Soft, asymmetrical bubble crest, nestled in the top of the shell.
        a.surface(BALL,-1,-.19f,center+.696f-.27f*duck,-.07f,.30f,.228f,.258f,SHELL,-19,2,4);
        for(int side=-1;side<=1;side+=2){
            float swing=step*side*(1-idle);
            float lift=.17f*Math.max(0,swing)+air*(side>0?.23f:.07f);
            float bootZ=.065f+.245f*swing+air*side*.18f;
            a.draw(BALL,-1,side*.317f,.37f+lift*.65f,bootZ*.55f,.225f,.256f,.24f,SHELL,0,0);
            a.draw(BALL,-1,side*.317f,.158f+lift,bootZ,.257f,.166f,.313f,BOOT,21*swing,0);
            a.draw(BALL,-1,side*.317f,.061f+lift,bootZ,.238f,.058f,.28f,0xff403358,16*swing,0);
            // Side energy cells and a pair of round bubble mitts.
            a.draw(BALL,-1,side*.699f,center+.076f,.015f,.071f,.207f,.209f,0xff421771,0,0);
            a.surface(BALL,-1,side*.744f,center+.076f,.015f,.055f,.159f,.159f,0xff9b47ff,0,0,5);
            float hello=side==1?wave:0;
            float armZ=.035f-.28f*swing;
            float handX=side*(.864f+air*.16f+hello*(.09f+.091f*(float)Math.sin(clock*14)));
            float handY=center-.34f+.22f*duck+.29f*air+.12f*Math.abs(swing)+.72f*hello;
            a.draw(BALL,-1,handX*.82f,(center+handY)*.5f-.08f,armZ*.55f,.157f,.176f,.165f,SHELL,0,0);
            a.surface(BALL,-1,handX,handY,armZ,.23f,.235f,.23f,0xff38196c,0,0,4);
        }
        a.ungroup();
    }
}
