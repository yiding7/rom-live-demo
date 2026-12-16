package dev.romlive.debug;

import android.content.Context;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.*;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Log;
import android.util.Range;
import android.util.Size;
import android.view.Surface;
import android.view.TextureView;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.os.SystemClock;

final class Capture {
    static { System.loadLibrary("romprobe"); }
    private static native long sample(ByteBuffer y, int w, int h, int row, int pixel);
    interface Listener extends LivePose.Listener {
        default void connecting() { state("连接中",false); }
        void state(String text, boolean active);
        void deviceError();
        void configured(String id, Size size, Range<Integer> range, int sensorDegrees);
    }

    private final CameraManager manager;
    private final android.content.res.AssetManager assets;
    private final ExecutorService inference=Executors.newSingleThreadExecutor(r -> new Thread(r,"RKNN"));
    private final TextureView view;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final HandlerThread worker = new HandlerThread("YUV");
    private final Handler analysis;
    private CameraDevice camera;
    private CameraCaptureSession session;
    private ImageReader reader;
    private Surface preview;
    private int generation;
    private boolean receiving;
    private Stats stats = new Stats();

    static final class Stats {
        LivePose pose;
        boolean sampleLuma;
        int preview;
        final AtomicInteger images = new AtomicInteger();
        final AtomicInteger repeats = new AtomicInteger();
        int lastHash;
        volatile float y = -1;
        volatile long lastNs;
        volatile float gapMs;
        volatile boolean requestGrid;
        volatile int[] latestGrid;
        final java.util.concurrent.atomic.AtomicReference<java.util.function.Consumer<Image>> face=
                new java.util.concurrent.atomic.AtomicReference<>();
    }

    Capture(Context context, TextureView view, Listener listener) {
        assets=context.getAssets();
        manager = context.getSystemService(CameraManager.class);
        this.view = view;
        this.listener = listener;
        worker.start();
        analysis = new Handler(worker.getLooper());
    }

    Stats stats() { return stats; }

    void onFrame() {
        if (session == null) return;
        stats.preview++;
        if (!receiving) {
            receiving = true;
            listener.state("采集中", true);
        }
    }

    void close() {
        ++generation;
        receiving = false;
        if(stats.pose!=null) stats.pose.close();
        if (session != null) { session.close(); session = null; }
        if (camera != null) { camera.close(); camera = null; }
        if (preview != null) { preview.release(); preview = null; }
        if (reader != null) {
            ImageReader old = reader;
            old.setOnImageAvailableListener(null, null);
            analysis.post(old::close);
            reader = null;
        }
        stats = new Stats();
    }

    void destroy() { close(); worker.quitSafely(); inference.shutdown(); }

    private void error(int token, String message, Exception cause) {
        if (token != generation) return;
        Log.e("RomLive", message, cause);
        close();
        listener.state(message, false);
    }

    // Camera2 lifecycle is confined to the main thread. Ignore late callbacks on restart.
    void open(Size size, int fps, boolean analyze, boolean pose, boolean inverted) {
        open(size,fps,analyze,pose,inverted,false);
    }

    void open(Size size, int fps, boolean analyze, boolean pose, boolean inverted, boolean portraits) {
        close();
        final int token = generation;
        listener.connecting();
        try {
            String selected = null;
            for (String id : manager.getCameraIdList()) {
                Integer facing = manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING);
                if (Integer.valueOf(CameraCharacteristics.LENS_FACING_EXTERNAL).equals(facing)) {
                    selected = id;
                    break;
                }
            }
            if (selected == null) { error(token, "未找到外接相机，请连接后重试", null); return; }
            CameraCharacteristics c = manager.getCameraCharacteristics(selected);
            StreamConfigurationMap map = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            if (map == null || (view!=null && !supports(map.getOutputSizes(SurfaceTexture.class), size))
                    || ((analyze || pose) && !supports(map.getOutputSizes(ImageFormat.YUV_420_888), size))) {
                error(token, "不支持此分辨率，请切换", null);
                return;
            }
            Range<Integer> target = null;
            Range<Integer>[] ranges = c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES);
            if (fps > 0 && ranges != null) {
                for (Range<Integer> r : ranges) if (r.getUpper() == fps) target = r;
            }
            if (fps > 0 && target == null) { error(token, "不支持该帧率，请选自动", null); return; }
            final Range<Integer> range = target;
            Integer sensor = c.get(CameraCharacteristics.SENSOR_ORIENTATION);
            listener.configured(selected, size, range, sensor == null ? 0 : sensor);
            manager.openCamera(selected, new CameraDevice.StateCallback() {
                public void onOpened(CameraDevice d) {
                    if (generation != token) { d.close(); return; }
                    camera = d;
                    stats.sampleLuma=analyze;
                    if(pose) stats.pose=new LivePose(assets,inference,listener,inverted,portraits);
                    configure(token, size, range, analyze || pose);
                }
                public void onDisconnected(CameraDevice d) {
                    d.close();
                    error(token, "相机断开，请重连后重试", null);
                }
                public void onError(CameraDevice d, int code) {
                    d.close();
                    if(token!=generation) return;
                    error(token, "相机错误 " + code + "，请重试", null);
                    if(code==ERROR_CAMERA_DEVICE) listener.deviceError();
                }
            }, main);
            main.postDelayed(() -> {
                if (token == generation && !receiving)
                    error(token, "无预览，请关闭分析或重连", null);
            }, 7000);
        } catch (Exception e) {
            error(token, "打开失败，请检查权限与占用", e);
        }
    }

    private static boolean supports(Size[] values, Size size) {
        return values != null && Arrays.asList(values).contains(size);
    }

    private void configure(int token, Size size, Range<Integer> range, boolean analyze) {
        try {
            List<Surface> outputs = new ArrayList<>();
            if(view!=null) {
                SurfaceTexture texture = view.getSurfaceTexture();
                texture.setDefaultBufferSize(size.getWidth(), size.getHeight());
                preview = new Surface(texture);
                outputs.add(preview);
            }
            if (analyze) {
                Stats sample = stats;
                reader = ImageReader.newInstance(size.getWidth(), size.getHeight(),
                        ImageFormat.YUV_420_888, 3);
                reader.setOnImageAvailableListener(r -> sampleY(r, sample), analysis);
                outputs.add(reader.getSurface());
            }
            CaptureRequest.Builder request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            for (Surface surface : outputs) request.addTarget(surface);
            if (range != null) request.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, range);
            camera.createCaptureSession(outputs, new CameraCaptureSession.StateCallback() {
                public void onConfigured(CameraCaptureSession s) {
                    if (token != generation) { s.close(); return; }
                    session = s;
                    try {
                        s.setRepeatingRequest(request.build(), null, main);
                    } catch (Exception e) { error(token, "取帧失败，请重试", e); }
                }
                public void onConfigureFailed(CameraCaptureSession s) {
                    s.close();
                    error(token, "配置失败，请关闭分析或降低分辨率", null);
                }
            }, main);
        } catch (Exception e) { error(token, "配置失败，请重试", e); }
    }

    private static void sampleY(ImageReader source, Stats s) {
        long received=SystemClock.elapsedRealtimeNanos();
        try (Image image = source.acquireLatestImage()) {
            if (image == null) return;
            if(s.pose!=null) s.pose.offer(image,received);
            java.util.function.Consumer<Image> request=s.face.getAndSet(null);
            if(request!=null)request.accept(image);
            if(!s.sampleLuma) {
                s.images.incrementAndGet();
                return;
            }
            Image.Plane p = image.getPlanes()[0];
            if (s.requestGrid) {
                s.requestGrid=false;
                s.latestGrid=Alignment.lumaGrid(image,p);
            }
            long result = sample(p.getBuffer(), image.getWidth(), image.getHeight(),
                    p.getRowStride(), p.getPixelStride());
            if (result < 0) return;
            s.y = (result >> 32) / 10f;
            if (s.images.get() > 0 && s.lastHash == (int) result) s.repeats.incrementAndGet();
            s.lastHash = (int) result;
            long now = image.getTimestamp();
            if (s.lastNs != 0 && now > s.lastNs) s.gapMs = (now - s.lastNs) / 1e6f;
            s.lastNs = now;
            s.images.incrementAndGet();
        } catch (IllegalStateException e) {
            Log.w("RomLive", "ImageReader closed", e);
        }
    }
}
