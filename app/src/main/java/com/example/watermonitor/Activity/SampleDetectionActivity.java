package com.example.watermonitor.Activity;

import android.Manifest;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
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
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.provider.MediaStore;
import android.util.Log;
import android.util.Size;
import android.view.Surface;
import android.view.SurfaceView;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;


import com.example.watermonitor.AffineTransformHelper;
import com.example.watermonitor.CorrectionResult;
import com.example.watermonitor.FeaturePoints;
import com.example.watermonitor.GaussianBlurProcessor;
import com.example.watermonitor.ImageBuffer;
import com.example.watermonitor.ImageCorrector;
import com.example.watermonitor.ImageProcessor;
import com.example.watermonitor.ImageUtils;
import com.example.watermonitor.Item;
import com.example.watermonitor.OverlayView;
import com.example.watermonitor.R;
import com.example.watermonitor.Result;
import com.example.watermonitor.SignalAligner;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;

import org.opencv.core.Mat;
import org.opencv.core.Point;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class SampleDetectionActivity extends AppCompatActivity {
    private static final String TAG = "样品测试";
    private ArrayList<Item> items;
    private FeaturePoints featurePoints;
    private double angle;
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
    private ImageCorrector imageCorrector;
    boolean EnableProcess = false;
    private TextView tv_show_progress;
    private float[] noSampleSpec;
    private float[] noSampleSpec_noAlign = new float[1080];
    int imageWidth = 1920;
    int imageHeight = 1080;
    int progressStatus = 0;
    private int processedImageCount = 0;
    private int take_photo_Count = 0;
    private Button btn_SampleDetect_NoSample;
    private Button btn_StartDetect;
    private Button btn_ExportData;
    private LineChart lineChart;
    private OverlayView overlayView;
    private Mat transform;
    List<org.opencv.core.Point> averagePoints;
    List<org.opencv.core.Point> refFeaturePoints = new ArrayList<>(Arrays.asList(
            new org.opencv.core.Point(1588, 233),
            new org.opencv.core.Point(712, 254),
            new org.opencv.core.Point(720, 620),
            new org.opencv.core.Point(1596, 600)
    ));



    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sample_detection);
        //控件绑定
        SampleDetection_surfaceView = findViewById(R.id.SampleDetect_surfaceView);
        btn_SampleDetect_NoSample = findViewById(R.id.btn_SampleDetect_NoSample);
        btn_StartDetect = findViewById(R.id.btn_SampleDetect_startDetect);
        btn_ExportData = findViewById(R.id.btn_ExportData);
        progressBar = findViewById(R.id.SampleDetect_progressBar);
        tv_show_progress = findViewById(R.id.TextView_SampleDetect_show_progress);
        lineChart = findViewById(R.id.Linechart_view);
        overlayView = findViewById(R.id.newTest_overlayView);
        //设置控件状态
        progressBar.setVisibility(View.INVISIBLE);
        tv_show_progress.setVisibility(View.INVISIBLE);
        btn_StartDetect.setVisibility(View.INVISIBLE);
        lineChart.setVisibility(View.GONE);
        // 从第一个页面获取传递的数据
        items = getIntent().getParcelableArrayListExtra("item_list");
        // 初始化 ImageBuffer，容量为10，数组长度为1080
        imageBuffer = new ImageBuffer(10, 1080);
        // 实例化 ImageCorrector 并进行校正
        imageCorrector = new ImageCorrector(SampleDetectionActivity.this,"device1.jpg");
        // 实例化特征点存储类
        featurePoints = new FeaturePoints();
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
                        noSampleSpec_noAlign = imageBuffer.calculateAverage();//计算均值
                        SignalAligner aligner = new SignalAligner();//固定质心
                        noSampleSpec = aligner.alignToCentroid(noSampleSpec_noAlign);

//                        Log.d(TAG, "run: 平均值:"+noSampleSpec[400]);
                        // 显示图表
                        displayGraph(noSampleSpec);
                    }
                });

            }
        });
        btn_StartDetect.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(SampleDetectionActivity.this, SampleDetailsActivity.class);
                intent.putExtra("NoSampleSpec", noSampleSpec); // 传递数据
//                intent.putExtra("angle",angle); //角度

//                transform = AffineTransformHelper.calculateAffineTransform(averagePoints, refFeaturePoints);
//                intent.putExtra("affineTransformMatrix", matToSerializableArray(transform));  //传递变换矩阵
//                AffineTransformHelper.logAffineTransformMatrix(transform);  // 打印矩阵

                intent.putParcelableArrayListExtra("item_list", new ArrayList<>(items));
                startActivity(intent);

            }
        });

        btn_ExportData.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportDataToCSV();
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


    private double[] matToSerializableArray(Mat mat) {
        double[] data = new double[(int) (mat.total() * mat.channels())];
        mat.get(0, 0, data);
        return data;
    }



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


    //导出光谱数据
    private void exportDataToCSV() {
        if (noSampleSpec == null || noSampleSpec.length == 0) {
            Log.e(TAG, "数据为空，无法导出");
            return;
        }

        // 构建CSV数据，将noSampleSpec数据排成一行
        StringBuilder data = new StringBuilder();
        for (float value : noSampleSpec) {
            data.append(value).append(",");
        }
        // 移除最后一个多余的逗号
        if (data.length() > 0) {
            data.setLength(data.length() - 1);
        }

        try {
            // 获取当前时间戳
            String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());

            // 定义文件名和路径，将文件保存到公共的Downloads目录下的一个新建目录
            String fileName = "NoSampleSpecData_" + timestamp + ".csv";
            File downloadsDirectory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            File customDirectory = new File(downloadsDirectory, "WaterMonitorData"); // 新建目录
            if (!customDirectory.exists()) {
                customDirectory.mkdirs(); // 如果目录不存在则创建
            }
            File file = new File(customDirectory, fileName);

            // 写入数据到文件
            FileWriter writer = new FileWriter(file);
            writer.append(data.toString());
            writer.flush();
            writer.close();

            Log.d(TAG, "数据已导出到: " + file.getAbsolutePath());
            Toast.makeText(this, "数据已导出到: " + file.getAbsolutePath(), Toast.LENGTH_LONG).show();
        } catch (IOException e) {
            Log.e(TAG, "导出数据失败", e);
        }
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
            if (ActivityCompat.checkSelfPermission(SampleDetectionActivity.this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                // 请求相机权限
                ActivityCompat.requestPermissions(SampleDetectionActivity.this, new String[]{Manifest.permission.CAMERA}, 200);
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
                                // 处理图像数据
                                processImage(image);
                            } catch (IOException e) {
                                throw new RuntimeException(e);
                            }finally {
                                // 确保在处理完成后关闭 image
                                image.close();
                            }
                            // 处理完成后继续下一次捕获
//                            Log.d(TAG, "处理完成，开始下一次捕获");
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
        Bitmap bitmap= ImageUtils.YUV_420_888toBitmap(image);
        Bitmap GaussianBlurBitmap = GaussianBlurProcessor.applyGaussianBlur(bitmap,5);
        // 校正图像
//        CorrectionResult cor_result = imageCorrector.correctImage(SampleDetectionActivity.this, GaussianBlurBitmap);
        //记录校正图像后得到的ordered_pts2
//        featurePoints.addPoints(cor_result.getOrderedPts2());
//        angle = cor_result.getRotatedAngle();


//        if (cor_result.getAlignedBitmap() == null) {
//            Log.e(TAG, "校正图像失败，无法继续处理");
//            return;
//        }
        //异步线程处理
        imageProcessor.processImageAsync(GaussianBlurBitmap, new ImageProcessor.TaskListener() {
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
                    //拍照保存在相册
                    take_photo_Count++;
//                    saveImageToGallery(result.rgbBitmap, take_photo_Count);
                    //这个地方是添加校正后的真实光谱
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
                        processedImageCount = 0;
                        noSampleSpec_noAlign = imageBuffer.calculateAverage();   //此处固定质心
                        SignalAligner aligner = new SignalAligner();
                        noSampleSpec = aligner.alignToCentroid(noSampleSpec_noAlign);
//                        Log.d(TAG, "run: 平均值:" + noSampleSpec[400]);
                        // 获取 featurePoints 的平均值
//                        averagePoints = featurePoints.getAveragePoints();

                        // 打印平均点的坐标
//                        for (Point pt : averagePoints) {
//                            Log.i("平均特征点", String.format("(%.2f, %.2f)", pt.x, pt.y));
//                        }
//                        // 使用 List 的 get 方法来访问点
//                        overlayView.setRectangle(
//                                (int) ((averagePoints.get(1).x + averagePoints.get(2).x) / 2),
//                                (int) ((averagePoints.get(0).x + averagePoints.get(3).x) / 2),
//                                (int) ((averagePoints.get(0).y + averagePoints.get(1).y) / 2),
//                                (int) ((averagePoints.get(2).y + averagePoints.get(3).y) / 2)
//                        ); // 设置新位置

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


    private ArrayList<double[]> convertPointsToArrayList(List<Point> points) {
        ArrayList<double[]> pointsArrayList = new ArrayList<>();
        for (Point point : points) {
            pointsArrayList.add(new double[]{point.x, point.y});
        }
        return pointsArrayList;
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

    //保存光谱图像
    private void saveImageToGallery(Bitmap bitmap,  int pictureCounter) {
        if (pictureCounter > 1) {
            return;
        }
        String title = "pic" + take_photo_Count;
        OutputStream fos;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, title + ".jpg");
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                values.put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/" + title);

                Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);

                if (uri != null) {
                    fos = getContentResolver().openOutputStream(uri);
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 100, fos);
                    if (fos != null) {
                        fos.close();
                    }
                }
            } else {
                String imagesDir = MediaStore.Images.Media.insertImage(getContentResolver(), bitmap, title, "Processed Image");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }




}
