package dev.romlive.debug;

import android.content.res.AssetManager;
import android.graphics.*;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;
import org.tensorflow.lite.Interpreter;

/** One worker owns the interpreter, crop and reusable buffers. No camera handles. */
final class FaceEngine implements AutoCloseable {
    static final int SIZE=192;
    static final class Crop {
        final float cx,cy,side;
        final int rows;
        private Crop(float x,float y,float side,int rows) {
            cx=x; cy=y; this.side=side; this.rows=rows;
        }
        static Crop from(float[] body,int p,int rows) {
            int l=p+8,r=p+11;
            if(!PoseMap.valid(body,l,rows) || !PoseMap.valid(body,r,rows)) return null;
            float dx=body[l]-body[r],dy=body[l+1]-body[r+1];
            float d=(float)Math.hypot(dx,dy);
            if(!(dx>.4f*d && d>=6 && d<rows/3f)) return null;
            float x=(body[l]+body[r])/2-.5f*dy;
            float y=(body[l+1]+body[r+1])/2+.5f*dx-(640-rows)/2;
            if(x<d || x>640-d || y<d || y>rows-d) return null;
            return new Crop(x,y,5*d,rows);
        }

        // Eye centering can run high as the player looks up. Try a wider crop
        // shifted toward the jaw, or use nose + ear span when the eyes disappear.
        static Crop recovery(float[] d,int rows,Crop eyes) {
            if(eyes!=null) return new Crop(eyes.cx,eyes.cy+.09f*eyes.side,eyes.side*1.2f,rows);
            if(!Float.isFinite(PitchAssist.angle(d,rows))) return null;
            float span=(float)Math.hypot(d[14]-d[17],d[15]-d[18]);
            return new Crop(d[5],d[6]+.15f*span-(640-rows)/2,span*2.25f,rows);
        }

        // TextureView's buffer includes the HAL transform but excludes View rotation/mirror.
        Matrix transform(int w,int h,int degrees) {
            boolean swap=degrees%180!=0;
            Matrix m=new Matrix();
            m.setTranslate(-w*.5f,-h*.5f);
            m.postRotate(degrees);
            m.postScale(640f/(swap?h:w),(float)rows/(swap?w:h));
            m.postTranslate(320-cx,rows*.5f-cy);
            m.postScale(SIZE/side,SIZE/side);
            m.postTranslate(SIZE/2f,SIZE/2f);
            return m;
        }
    }

    private final Interpreter interpreter;
    private final Bitmap crop=Bitmap.createBitmap(SIZE,SIZE,Bitmap.Config.ARGB_8888);
    private final Canvas canvas=new Canvas(crop);
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final int[] pixels=new int[SIZE*SIZE];
    private final float[] mesh=new float[468*3];
    private final ByteBuffer rgb=buffer(SIZE*SIZE*3),points=buffer(mesh.length),presence=buffer(1);
    private final Object[] inputs={rgb};
    private final Map<Integer,Object> outputs=new HashMap<>();
    private static ByteBuffer buffer(int floats) {
        return ByteBuffer.allocateDirect(4*floats).order(ByteOrder.nativeOrder());
    }

    FaceEngine(AssetManager assets) throws IOException {
        try(InputStream in=assets.open("face_landmark.tflite")) {
            ByteBuffer model=ByteBuffer.allocateDirect(in.available()).order(ByteOrder.nativeOrder());
            byte[] part=new byte[65536];
            int n;
            while((n=in.read(part))!=-1) model.put(part,0,n);
            model.flip();
            interpreter=new Interpreter(model,new Interpreter.Options().setNumThreads(2));
        }
        outputs.put(0,points);
        outputs.put(1,presence);
    }

    FaceSignals.Sample detect(Bitmap frame,Crop region,Crop retry,int rotation) {
        FaceSignals.Sample sample=region==null?null:run(frame,region,rotation);
        return sample!=null || retry==null?sample:run(frame,retry,rotation);
    }

    FaceSignals.Sample run(Bitmap frame,Crop region,int rotation) {
        canvas.drawColor(Color.BLACK);
        canvas.drawBitmap(frame,region.transform(frame.getWidth(),frame.getHeight(),rotation),paint);
        crop.getPixels(pixels,0,SIZE,0,0,SIZE,SIZE);
        return infer(pixels);
    }
    FaceSignals.Sample infer(int[] pixels) {
        rgb.clear();
        for(int c:pixels) {
            rgb.putFloat(((c>>16)&255)/255f);
            rgb.putFloat(((c>>8)&255)/255f);
            rgb.putFloat((c&255)/255f);
        }
        rgb.rewind();
        points.clear();
        presence.clear();
        interpreter.runForMultipleInputsOutputs(inputs,outputs);
        float score=(float)(1/(1+Math.exp(-presence.getFloat(0))));
        points.rewind();
        points.asFloatBuffer().get(mesh);
        // Reject an off-center face (e.g. a bystander at the edge of the crop).
        float x=(mesh[33*3]+mesh[263*3])/2, y=(mesh[33*3+1]+mesh[263*3+1])/2;
        if(!(Math.hypot(x-SIZE*.5,y-SIZE*.4)<SIZE*.20)) return null;
        return FaceSignals.measure(mesh,score);
    }
    public void close() {
        interpreter.close();
        crop.recycle();
    }
}
