package com.xeo;

import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.hardware.usb.*;
import android.os.Handler;
import android.os.IBinder;
import android.os.Messenger;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

/** CDC data only. Never claim the camera or the Espressif JTAG interface. */
public final class EyeService extends Service {
    final EyeState state=new EyeState();
    private UsbManager usb;
    private Messenger endpoint;
    private volatile boolean lobby;
    private volatile long lastUpdate;
    private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> loop;
    private UsbDeviceConnection port;
    private UsbInterface data;
    private UsbEndpoint in,out;
    // Retain refusal across activity switches, including the permission dialog itself.
    private static volatile String requested;
    private long nextScan,nextPing;
    private final byte[] buffer=new byte[64];
    private final StringBuilder line=new StringBuilder();

    @Override public void onCreate(){
        super.onCreate();
        usb=getSystemService(UsbManager.class);
        endpoint=new Messenger(new Handler(getMainLooper(),message->{
            if(message.what!=EyeUsb.UPDATE || loop==null)return true;
            boolean local=message.sendingUid==Process.myUid();
            String report=message.getData().getString("scene");
            long now=SystemClock.elapsedRealtime();
            if(state.receive(report,local,now)){
                lobby=local;
                lastUpdate=now;
            }
            return true;
        }));
    }

    @Override public IBinder onBind(Intent intent){
        loop=worker.scheduleWithFixedDelay(this::step,0,20,TimeUnit.MILLISECONDS);
        return endpoint.getBinder();
    }

    @Override public boolean onUnbind(Intent intent){
        lobby=false;
        loop.cancel(false);
        loop=null;
        state.pause();
        worker.execute(()->{
            try{if(port!=null) write("STATE IDLE\n");}
            catch(IOException | RuntimeException ignored){}
            close();
        });
        return false;
    }

    @Override public void onDestroy(){
        worker.shutdown();
        super.onDestroy();
    }

    private void close(){
        if(port!=null){
            try{port.releaseInterface(data);}
            catch(RuntimeException ignored){}
            port.close();
            port=null;
        }
        line.setLength(0);
    }
    private void step(){
        long now=SystemClock.elapsedRealtime();
        try{
            if(lastUpdate==0 || now-lastUpdate>2500){
                if(port!=null){write("STATE IDLE\n");close();}
                return;
            }
            EyeState.Update update=state.poll(now);
            if(port!=null && update!=null && !update.wire.isEmpty())write(update.wire);
            if(port==null){
                if(usb!=null && now>=nextScan){nextScan=now+800;scan();}
                return;
            }
            if(now>=nextPing){
                write("PING\n");
                String response=read("PONG ",350);
                if(response==null)throw new IOException("heartbeat timeout");
                Log.d("XeoEye",response);
                nextPing=now+1000;
            }
        }catch(IOException | RuntimeException failure){
            Log.w("XeoEye",failure.toString());
            close();
            nextScan=now+1000;
        }
    }
    private void scan() throws IOException {
        UsbDevice candidate=null;
        for(UsbDevice d:usb.getDeviceList().values()){
            if(d.getVendorId()!=0x303a || d.getProductId()!=0x1001)continue;
            if(candidate!=null)return;
            candidate=d;
        }
        if(candidate==null){requested=null;return;}
        data=null;in=out=null;
        for(int i=0;i<candidate.getInterfaceCount();i++){
            UsbInterface iface=candidate.getInterface(i);
            if(iface.getInterfaceClass()!=UsbConstants.USB_CLASS_CDC_DATA)continue;
            data=iface;
            for(int j=0;j<data.getEndpointCount();j++){
                UsbEndpoint ep=data.getEndpoint(j);
                if(ep.getType()!=UsbConstants.USB_ENDPOINT_XFER_BULK)continue;
                if(ep.getDirection()==UsbConstants.USB_DIR_IN)in=ep;
                else out=ep;
            }
            break;
        }
        if(in==null || out==null)return;
        if(!usb.hasPermission(candidate)){
            // Poll hasPermission after the dialog. A refusal lasts for this attachment.
            if(lobby && !candidate.getDeviceName().equals(requested)){
                requested=candidate.getDeviceName();
                Intent intent=new Intent(getPackageName()+".USB_PERMISSION").setPackage(getPackageName());
                usb.requestPermission(candidate,PendingIntent.getBroadcast(this,0,intent,PendingIntent.FLAG_IMMUTABLE));
            }
            return;
        }
        requested=null;
        port=usb.openDevice(candidate);
        if(port==null || !port.claimInterface(data,true))throw new IOException("CDC busy");
        String hello=null;
        for(int attempt=0;attempt<3 && hello==null;attempt++){
            write("\nHELLO 1\n");
            hello=read("XEO-EYE 1 ",300);
        }
        if(hello==null)throw new IOException("no compatible XEO Eye");
        Log.i("XeoEye",hello);
        state.resetTransport();
        nextPing=0;
    }
    private void write(String text) throws IOException {
        byte[] bytes=text.getBytes(StandardCharsets.US_ASCII);
        if(port.bulkTransfer(out,bytes,bytes.length,100)!=bytes.length)
            throw new IOException("CDC write failed");
    }
    private String read(String prefix,int timeout){
        long end=SystemClock.elapsedRealtime()+timeout;
        do{
            int n=port.bulkTransfer(in,buffer,buffer.length,80);
            for(int i=0;i<n;i++){
                char c=(char)(buffer[i]&255);
                if(c=='\n'){
                    String result=line.toString();
                    line.setLength(0);
                    if(result.startsWith(prefix))return result;
                }else if(c!='\r' && line.length()<96)line.append(c);
            }
        }while(SystemClock.elapsedRealtime()<end);
        return null;
    }
}
