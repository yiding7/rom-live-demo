package com.xeo;
import static android.opengl.GLES30.*;

final class GL {
    private static int shader(int kind,String src){
        int s=glCreateShader(kind);
        glShaderSource(s,src);glCompileShader(s);
        int[] ok={0};glGetShaderiv(s,GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0)throw new IllegalStateException(glGetShaderInfoLog(s));
        return s;
    }
    static int link(String vs,String fs) {
        int program=glCreateProgram(),v=shader(GL_VERTEX_SHADER,vs),f=shader(GL_FRAGMENT_SHADER,fs);
        glAttachShader(program,v);glAttachShader(program,f);glLinkProgram(program);
        glDeleteShader(v);glDeleteShader(f);
        int[] ok={0};glGetProgramiv(program,GL_LINK_STATUS,ok,0);
        if(ok[0]==0)throw new IllegalStateException(glGetProgramInfoLog(program));
        return program;
    }
}
