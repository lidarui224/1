package com.example.watermonitor.Activity;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureFailure;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.util.Size;
import android.view.Surface;
import android.view.SurfaceView;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.example.watermonitor.ImageBuffer;
import com.example.watermonitor.ImageProcessor;
import com.example.watermonitor.ImageUtils;
import com.example.watermonitor.R;
import com.example.watermonitor.Result;
import com.example.watermonitor.SignalAligner;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class SpeciesIdentificationActivity extends AppCompatActivity {

    private static final String TAG = "样品鉴别";
    //    private ArrayList<Item> items;
    private String mCameraId;
    private CameraManager mCameraManager;
    private CameraDevice mCameraDevice;
    private ImageReader imageReader;
    private ImageBuffer imageBuffer;
    private CameraCaptureSession mCaptureSession;
    CaptureRequest.Builder captureBuilder = null;
    private Handler handler = new Handler(); // 用于更新UI的Handler
    public boolean isCameraOpened = false;
    private SurfaceView SampleDetection_surfaceView;
    private ProgressBar progressBar;
    boolean EnableProcess = false;
    private TextView tv_show_progress;
    private float[] noSampleSpec;
    private float[] noSampleSpec_noAlign = new float[1080];
    int imageWidth = 1920;
    int imageHeight = 1080;
    int progressStatus = 0;
    private int processedImageCount = 0;
    private Button btn_SampleDetect_NoSample;
    private Button btn_StartDetect;
    private Button btn_ExportData;
    private LineChart lineChart;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_species_identification);
        //控件绑定
        SampleDetection_surfaceView = findViewById(R.id.SampleDetect_surfaceView_SpeciesIdentification);
        btn_SampleDetect_NoSample = findViewById(R.id.btn_SampleDetect_NoSample_SpeciesIdentification);
        btn_StartDetect = findViewById(R.id.btn_SampleDetect_startDetect_SpeciesIdentification);
        btn_ExportData = findViewById(R.id.btn_ExportData_SpeciesIdentification);
        progressBar = findViewById(R.id.SampleDetect_progressBar_SpeciesIdentification);
        tv_show_progress = findViewById(R.id.TextView_SampleDetect_show_progress_SpeciesIdentification);
        lineChart = findViewById(R.id.Linechart_view_SpeciesIdentification);
        //设置控件状态
        progressBar.setVisibility(View.INVISIBLE);
        tv_show_progress.setVisibility(View.INVISIBLE);
        btn_StartDetect.setVisibility(View.INVISIBLE);
        lineChart.setVisibility(View.GONE);
        // 从第一个页面获取传递的数据
//        items = getIntent().getParcelableArrayListExtra("item_list");
        // 初始化 ImageBuffer，容量为10，数组长度为1080
        imageBuffer = new ImageBuffer(10, 1080);
        //打开摄像头
        openCamera();
        //设置点击事件
        btn_SampleDetect_NoSample.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                EnableProcess = true;
                btn_SampleDetect_NoSample.setEnabled(false);
                btn_StartDetect.setEnabled(false);
                stopPreview();  // 停止预览
                progressBar.setVisibility(View.VISIBLE);
                tv_show_progress.setVisibility(View.VISIBLE);
                progressBar.setProgress(0);
                progressStatus = 0;
                captureMultipleImages(20, new Runnable() {
                    @Override
                    public void run() { //进度完成之后执行
                        // 计算平均值 固定质心  并存储到 noSampleSpec
                        //计算均值
                        noSampleSpec_noAlign = imageBuffer.calculateAverage();
                        //固定质心
                        SignalAligner aligner = new SignalAligner();
                        noSampleSpec = aligner.alignToCentroid(noSampleSpec_noAlign);

                        Log.d(TAG, "run: 平均值:"+noSampleSpec[400]);
                        // 显示图表
                        displayGraph(noSampleSpec);
                    }
                });

            }
        });
        btn_StartDetect.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(SpeciesIdentificationActivity.this, SpeciesIdentificationDetailsActivity.class);
                intent.putExtra("NoSampleSpec", noSampleSpec); // 传递数据
//                intent.putParcelableArrayListExtra("item_list", new ArrayList<>(items));
                startActivity(intent);

            }
        });

        btn_ExportData.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Log.d(TAG, "onClick: 暂不执行");
            }
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        closeCamera();

    }

    @Override
    protected void onResume() {
        super.onResume();
        openCamera();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        closeCamera();
    }



    //显示图表
    private void displayGraph(float[] data) {
        List<Entry> entries = new ArrayList<>();
        for (int i = 0; i < data.length; i++) {
            entries.add(new Entry(i, data[i]));
        }

        LineDataSet dataSet = new LineDataSet(entries, "NoSampleSpec");
        LineData lineData = new LineData(dataSet);
        lineChart.setData(lineData);
        lineChart.invalidate(); // refresh
        lineChart.setVisibility(View.VISIBLE);
    }
    //打开摄像头
    public void openCamera() {
        mCameraManager = (CameraManager) getSystemService(CAMERA_SERVICE);
        try {
            mCameraId = mCameraManager.getCameraIdList()[0]; // 获取第一个相机的ID
        } catch (CameraAccessException e) {
            e.printStackTrace();
        }

        try {
            if (ActivityCompat.checkSelfPermission(SpeciesIdentificationActivity.this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                // 请求相机权限
                ActivityCompat.requestPermissions(SpeciesIdentificationActivity.this, new String[]{Manifest.permission.CAMERA}, 200);
                return;
            }
            mCameraManager.openCamera(mCameraId, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(@NonNull CameraDevice cameraDevice) {
                    isCameraOpened = true;
                    mCameraDevice = cameraDevice;
                    setupImageReader();
                    createCaptureSession();

                }
                @Override
                public void onDisconnected(@NonNull CameraDevice cameraDevice) {
                    cameraDevice.close();
                    mCameraDevice = null;
                    isCameraOpened = false;
                    Log.d(TAG, "onDisconnected: 相机已断开连接");
                }

                @Override
                public void onError(@NonNull CameraDevice cameraDevice, int i) {
                    cameraDevice.close();
                    mCameraDevice = null;
                    isCameraOpened = false;
                }
            }, null);
        } catch (CameraAccessException e) {
            e.printStackTrace();
        }




    }
    //设置图片分析器
    public void setupImageReader() {
        try {
            CameraCharacteristics characteristics = mCameraManager.getCameraCharacteristics(mCameraId);
            StreamConfigurationMap map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);

            // 获取相机支持的分辨率列表
            Size[] sizes = map.getOutputSizes(ImageFormat.YUV_420_888);
            for (Size size : sizes) {
//                Log.d(TAG, "Supported size: " + size.getWidth() + "x" + size.getHeight());
            }

            // 选择合适的分辨率，这里我们选择1920*1080
            if (sizes.length > 0) {
                imageWidth = 1920;
                imageHeight = 1080;
            }

            int maxImages = 20;
            imageReader = ImageReader.newInstance(imageWidth, imageHeight, ImageFormat.YUV_420_888, maxImages);
            imageReader.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
                @Override
                public void onImageAvailable(ImageReader reader) {
                    if (EnableProcess) {
//                        Log.d(TAG, "开始处理");
                        Image image = reader.acquireNextImage(); // 处理图像
                        if (image != null) {
//                            Log.d(TAG, "开始处理 图像高：" + image.getHeight() + " 图像宽:" + image.getWidth());
                            try {
                                processImage(image); // 处理图像数据
                            } catch (IOException e) {
                                throw new RuntimeException(e);
                            }finally {
                                image.close();
                            }
                        }
                    } else {
                        // 移除未处理的图像
                        Image image = reader.acquireLatestImage();
                        if (image != null) {
                            image.close();
                        }
                        Log.d(TAG, "未开始处理");
                    }
                }
            }, null);

        } catch (CameraAccessException e) {
            e.printStackTrace();
        }
    }
    //设置相机参数
    private void createCaptureSession() {
        try {

            Surface surface = SampleDetection_surfaceView.getHolder().getSurface();
            Surface imageReaderSurface = imageReader.getSurface();
            mCameraDevice.createCaptureSession(Arrays.asList(imageReaderSurface,surface), new CameraCaptureSession.StateCallback() {
                @Override
                public void onConfigured(@NonNull CameraCaptureSession cameraCaptureSession) {
                    mCaptureSession = cameraCaptureSession;
                    try {
                        captureBuilder = mCameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                        captureBuilder.addTarget(surface);
                        captureBuilder.addTarget(imageReaderSurface);
                        captureBuilder.set(CaptureRequest.SENSOR_SENSITIVITY, 20); // 设置感光度
                        captureBuilder.set(CaptureRequest.SENSOR_EXPOSURE_TIME, 10000000L); // 曝光时间 0.02s
                        captureBuilder.set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_OFF); //关闭白平衡
                        captureBuilder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF); //关闭自动曝光
                        captureBuilder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF);//关闭自动对焦
//                        captureBuilder.set(CaptureRequest.LENS_FOCAL_LENGTH, 26.0f);   // 设置焦距为26mm
                        captureBuilder.set(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF); //关闭光学防抖
                        captureBuilder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH);      // 打开闪光灯
                        // 设置缩放区域
                        float zoomLevel = 2.0f; // 2倍放大
                        setZoom(captureBuilder, zoomLevel);
                    } catch (CameraAccessException e) {
                        e.printStackTrace();
                    }
                    Log.d(TAG, "捕获参数配置完成,开始预览 " );
                    previewSpec();   //高速预览
                }
                @Override
                public void onConfigureFailed(@NonNull CameraCaptureSession cameraCaptureSession) {
                    Log.e(TAG, "Failed to create capture session");
                }
            }, null);
        } catch (CameraAccessException e) {
            e.printStackTrace();
        }
    }

    //预览画面  一直发送 CaptureRequest 给相机设备
    private void previewSpec() {
        try {
            captureBuilder.removeTarget(imageReader.getSurface());
            mCaptureSession.setRepeatingRequest(captureBuilder.build(), null, null);
        } catch (CameraAccessException e) {
            throw new RuntimeException(e);
        }
    }

    // 停止预览画面
    private void stopPreview() {
        if (mCaptureSession != null) {
            try {
                // 停止发送CaptureRequest
                mCaptureSession.stopRepeating();
                // 可以在这里关闭CameraDevice和CaptureSession，但这取决于你的应用逻辑
                // 注意：关闭CameraDevice和CaptureSession应该在非主线程中进行，以避免阻塞UI线程
            } catch (CameraAccessException e) {
                // 处理异常
                e.printStackTrace();
            }
        }
    }

    // 多次捕获
    private void captureMultipleImages(final int count, final Runnable onComplete) {
        if (count <= 0) {
            onComplete.run();
            return;
        }
        try {
            captureBuilder.addTarget(imageReader.getSurface());
            mCaptureSession.capture(captureBuilder.build(), new CameraCaptureSession.CaptureCallback() {
                @Override
                public void onCaptureCompleted(@NonNull CameraCaptureSession session, @NonNull CaptureRequest request, @NonNull TotalCaptureResult result) {
                    super.onCaptureCompleted(session, request, result);
                    handler.post(new Runnable() {
                        @Override
                        public void run() {

                            if (count > 1) {
                                captureMultipleImages(count - 1, onComplete);
                            } else {
                                onComplete.run();
                            }
                        }
                    });
                }
                @Override
                public void onCaptureFailed(@NonNull CameraCaptureSession session, @NonNull CaptureRequest request, @NonNull CaptureFailure failure) {
                    super.onCaptureFailed(session, request, failure);
                    Log.e(TAG, "Capture failed: " + failure.getReason());
                    onComplete.run();
                }
            }, null);
        } catch (CameraAccessException e) {
            throw new RuntimeException(e);
        }
    }

    //图像处理
    private void processImage(Image image) throws IOException {
        // 创建一个 ImageProcessor 类的实例
        ImageProcessor imageProcessor = new ImageProcessor();
        //异步线程处理
        Bitmap bitmap= ImageUtils.YUV_420_888toBitmap(image);
        imageProcessor.processImageAsync(bitmap, new ImageProcessor.TaskListener() {
            @Override
            public void onTaskCompleted(Result result) {
                //处理计算结果
                if (result != null){
//                    Log.d(TAG, "processing image");
//                    Log.d(TAG, "onTaskCompleted: sum的长度"+result.rgbSumValues.length);
//                    Log.d(TAG, "onTaskCompleted: sum的值"+result.rgbSumValues[400]);
                    Log.d(TAG, "onTaskCompleted: 图像处理完成");

                    // 将结果添加到 ImageBuffer
                    imageBuffer.add(result.rgbSumValues);
//                    imageBuffer.add(result.rgbRealSumValues);

                    progressStatus++;
                    Log.d(TAG, "onTaskCompleted: 次数："+progressStatus);
                    progressBar.setProgress(progressStatus);
                    // 计算百分比（浮点数）
                    float percentage = ((float) progressStatus / 20) * 100;
                    // 格式化百分比，保留两位小数
                    String formattedPercentage = String.format("%.2f%%", percentage);
                    tv_show_progress.setText("进度:"+formattedPercentage);

                    // 增加已处理图像计数
                    processedImageCount++;
                    // 检查是否所有图像都已处理完
                    if (processedImageCount >= 20) {
                        noSampleSpec_noAlign = imageBuffer.calculateAverage();
                        SignalAligner aligner = new SignalAligner();
                        noSampleSpec = aligner.alignToCentroid(noSampleSpec_noAlign);
//                        noSampleSpec = imageBuffer.calculateAverage();
                        Log.d(TAG, "run: 平均值:" + noSampleSpec[400]);

                        // 恢复按钮状态并预览
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                btn_StartDetect.setVisibility(View.VISIBLE);
                                btn_StartDetect.setEnabled(true);
                                btn_SampleDetect_NoSample.setEnabled(true);
                                previewSpec();
                            }
                        });
                    }
                }else {
                    Log.e(TAG, "Failed to process image");
                }

            }
        });


    }
    //设置相机放大
    private void setZoom(CaptureRequest.Builder captureBuilder, float zoomLevel) throws CameraAccessException {
        Rect zoomRect = getZoomRect(zoomLevel);
        captureBuilder.set(CaptureRequest.SCALER_CROP_REGION, zoomRect);
    }
    //设置相机放大区域
    private Rect getZoomRect(float zoomLevel) throws CameraAccessException {
        CameraCharacteristics characteristics = mCameraManager.getCameraCharacteristics(mCameraId);
        Rect sensorArraySize = characteristics.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);

        int cropWidth = (int) (sensorArraySize.width() / zoomLevel);
        int cropHeight = (int) (sensorArraySize.height() / zoomLevel);
        int cropStartX = (sensorArraySize.width() - cropWidth) / 2;
        int cropStartY = (sensorArraySize.height() - cropHeight) / 2;

        return new Rect(cropStartX, cropStartY, cropStartX + cropWidth, cropStartY + cropHeight);
    }
    //关闭摄像头
    public void closeCamera() {

        if (mCaptureSession != null) {
            mCaptureSession.close();
            mCaptureSession = null;
        }
        if (mCameraDevice != null) {
            mCameraDevice.close();
            mCameraDevice = null;
        }
        isCameraOpened = false;
    }

}