package com.example.watermonitor.Activity;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.ImageFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureFailure;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.TotalCaptureResult;
import android.media.Image;
import android.media.ImageReader;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.Handler;
import android.text.InputType;
import android.util.Log;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import com.example.watermonitor.ChartHelper;
import com.example.watermonitor.CrossCorrelation;
import com.example.watermonitor.GaussianBlurProcessor;
import com.example.watermonitor.ImageBuffer;
import com.example.watermonitor.ImageProcessor;
import com.example.watermonitor.ImageUtils;
import com.example.watermonitor.Item;
import com.example.watermonitor.ItemDatabase;
import com.example.watermonitor.R;
import com.example.watermonitor.Result;
import com.github.mikephil.charting.charts.LineChart;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.opencv.core.CvType;
import org.opencv.core.Mat;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class SampleDetailsActivity extends AppCompatActivity {
    private static final String TAG = "测试";
    // 定义必要的成员变量
    private int imageCount = 0;
    private int processedImageCount = 0;
    private static final int TOTAL_IMAGES = 20;
    private ImageReader imageReader;
    private ImageBuffer imageBuffer;
    private CameraCaptureSession mCaptureSession;
    private CameraDevice mCameraDevice;
    private CameraManager mCameraManager;
    private String mCameraId;
    private Handler handler = new Handler();
    private float[] noSampleSpec;
    private float[] SampleSpec;
    private float[] compensated_SampleSpec;
    private List<Item> items;
    private ArrayAdapter<String> adapter;
    private Item selectedItem = null;
    private ListView itemList;
    private TextView itemInfo;
    private Button btn1,btn2;
    private Switch uploadSwitch;
    private ProgressBar progressBar;
    private TextView tv_show_progress;
    private RadioGroup radioGroup;
    private LineChart lineChart_spec;
    private LineChart lineChart_sample;
    private ChartHelper chartHelper_spec;
    private ChartHelper chartHelper_sample;
    private SurfaceView previewSurface;
    private SurfaceHolder previewHolder;
    int progressStatus = 0;
    private int uploadCount = 0;
    private TextView uploadCountText;
    private Mat transform;  //变换矩阵
    private double angle;
    private CrossCorrelation crossCorrelation;




    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sample_details);



        // 获取传递的数据
        Intent intent = getIntent();
        noSampleSpec = intent.getFloatArrayExtra("NoSampleSpec");
        angle = intent.getDoubleExtra("angle",0);
//        double[] transformData = getIntent().getDoubleArrayExtra("affineTransformMatrix");
//        transform = new Mat(2, 3, CvType.CV_64F);
//        transform.put(0, 0, transformData);


        //检查数据是否获取成功
        if (noSampleSpec != null) {
            // 处理获取的数据
            // 创建 CrossCorrelation 对象
            crossCorrelation = new CrossCorrelation(noSampleSpec);
            for (float value : noSampleSpec) {
//                Log.d("SampleDetailsActivity", "NoSampleSpec value: " + value);
            }
        } else {
            Log.e("SampleDetailsActivity", "Failed to receive NoSampleSpec data");
        }

//        items = new ArrayList<>();
//        items.add(new Item("水样1", 0, 0, 0));
//        items.add(new Item("水样2", 0, 0, 0));
        // 获取从第上个页面传递过来的数据
        items = getIntent().getParcelableArrayListExtra("item_list");



        itemList = findViewById(R.id.item_list);
        itemInfo = findViewById(R.id.item_info);
        btn1 = findViewById(R.id.btn1);
        btn2 = findViewById(R.id.btn2);
        uploadSwitch = findViewById(R.id.upload_switch);
        uploadCountText = findViewById(R.id.upload_count_text);
        radioGroup = findViewById(R.id.radio_group);
        progressBar = findViewById(R.id.SampleDetails_progressBar);
        tv_show_progress = findViewById(R.id.TextView_SampleDetails_show_progress);
        lineChart_spec = findViewById(R.id.line_chart);
        lineChart_sample = findViewById(R.id.line_chart_sample);
        chartHelper_spec = new ChartHelper(lineChart_spec);
        chartHelper_sample = new ChartHelper(lineChart_sample);
        previewSurface = findViewById(R.id.preview_surface);
        previewHolder = previewSurface.getHolder();

        List<String> itemNames = new ArrayList<>();
        for (Item item : items) {
            itemNames.add(item.getName());
        }

        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, itemNames);
        itemList.setAdapter(adapter);

        itemList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                selectedItem = items.get(position);
                displayItemInfo(selectedItem);

                // 重置上传次数并更新显示
                uploadCount = 0;
                updateUploadCountText();

                btn1.setEnabled(true);
                btn2.setEnabled(true);
            }
        });

        itemList.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, final int position, long id) {
                final String[] options = {"重命名", "删除"};
                new AlertDialog.Builder(SampleDetailsActivity.this)
                        .setItems(options, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                switch (which) {
                                    case 0:
                                        renameItem(position);
                                        break;
                                    case 1:
                                        deleteItem(position);
                                        break;
                                }
                            }
                        }).show();
                return true;
            }
        });

        uploadSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isChecked) {
                    // 上传数据并增加上传次数
                    if (selectedItem != null) {
                        Toast.makeText(SampleDetailsActivity.this, "上传功能已打开！", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(SampleDetailsActivity.this, "请先选择一个项目！", Toast.LENGTH_SHORT).show();
                        uploadSwitch.setChecked(false);
                    }
                }else {
                    Toast.makeText(SampleDetailsActivity.this, "数据上传功能关闭！", Toast.LENGTH_SHORT).show();
                }
            }
        });



        //添加水样标签
        findViewById(R.id.add_item_button).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addItem();
            }
        });


        // 初始化缓冲区，容量为10，数组长度为1080
        imageBuffer = new ImageBuffer(10, 1080);
        // 打开摄像头并保持闪光灯开启
        previewHolder.addCallback(new SurfaceHolder.Callback() {
            @Override
            public void surfaceCreated(SurfaceHolder holder) {
                openCameraAndKeepFlashOn();
            }

            @Override
            public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            }

            @Override
            public void surfaceDestroyed(SurfaceHolder holder) {
                closeCamera();
            }
        });

        //预测值
        btn1.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectedItem != null) {
                    progressBar.setVisibility(View.VISIBLE);
                    tv_show_progress.setVisibility(View.VISIBLE);
                    progressBar.setProgress(0);
                    progressStatus = 0;
                    imageCount = 0;
                    processedImageCount = 0;
                    btn1.setEnabled(false);
                    btn2.setEnabled(false);
//                    openCameraAndCaptureImages();
                    captureImages(); // 只进行图像捕获


                } else {
                    Toast.makeText(SampleDetailsActivity.this, "请先选择一个项目", Toast.LENGTH_SHORT).show();
                }
            }
        });

        //录入监测值
        btn2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectedItem != null) {
                    updateReferenceValues();
                } else {
                    Toast.makeText(SampleDetailsActivity.this, "请先选择一个项目", Toast.LENGTH_SHORT).show();
                }
            }
        });


    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        closeCamera();
    }

    // 打开摄像头并保持闪光灯开启
    private void openCameraAndKeepFlashOn() {
        mCameraManager = (CameraManager) getSystemService(CAMERA_SERVICE);
        try {
            mCameraId = mCameraManager.getCameraIdList()[0]; // 获取第一个相机的ID
            if (ActivityCompat.checkSelfPermission(SampleDetailsActivity.this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                // 请求相机权限
                ActivityCompat.requestPermissions(SampleDetailsActivity.this, new String[]{Manifest.permission.CAMERA}, 200);
                return;
            }
            mCameraManager.openCamera(mCameraId, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(@NonNull CameraDevice cameraDevice) {
                    mCameraDevice = cameraDevice;
                    setupImageReader();
                    createPreviewSessionAndKeepFlashOn();
                }

                @Override
                public void onDisconnected(@NonNull CameraDevice cameraDevice) {
                    cameraDevice.close();
                    mCameraDevice = null;
                }

                @Override
                public void onError(@NonNull CameraDevice cameraDevice, int i) {
                    cameraDevice.close();
                    mCameraDevice = null;
                }
            }, null);
        } catch (CameraAccessException e) {
            e.printStackTrace();
        }
    }

    // 创建捕获会话并保持闪光灯开启
    private void createPreviewSessionAndKeepFlashOn() {
        try {
            Surface surface = imageReader.getSurface();
            Surface previewSurface = previewHolder.getSurface();
            mCameraDevice.createCaptureSession(Arrays.asList(previewSurface,surface), new CameraCaptureSession.StateCallback() {
                @Override
                public void onConfigured(@NonNull CameraCaptureSession cameraCaptureSession) {
                    mCaptureSession = cameraCaptureSession;
                    try {
                        CaptureRequest.Builder previewRequestBuilder = mCameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                        previewRequestBuilder.addTarget(previewSurface);
                        previewRequestBuilder.set(CaptureRequest.SENSOR_SENSITIVITY, 20);
                        previewRequestBuilder.set(CaptureRequest.SENSOR_EXPOSURE_TIME, 10000000L);
                        previewRequestBuilder.set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_OFF);
                        previewRequestBuilder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF);
                        previewRequestBuilder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF);
                        previewRequestBuilder.set(CaptureRequest.LENS_FOCAL_LENGTH, 26.0f);
                        previewRequestBuilder.set(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF);
                        previewRequestBuilder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH); // 开启闪光灯
                        float zoomLevel = 2.0f; // 2倍放大
                        setZoom(previewRequestBuilder, zoomLevel);
                        mCaptureSession.setRepeatingRequest(previewRequestBuilder.build(), null, handler);
                    } catch (CameraAccessException e) {
                        e.printStackTrace();
                    }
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

    // 捕获多张图像
    private void captureImages() {
        try {
            CaptureRequest.Builder captureBuilder = mCameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
            captureBuilder.addTarget(imageReader.getSurface());
            captureBuilder.set(CaptureRequest.SENSOR_SENSITIVITY, 20);
            captureBuilder.set(CaptureRequest.SENSOR_EXPOSURE_TIME, 10000000L);
            captureBuilder.set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_OFF);
            captureBuilder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF);
            captureBuilder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF);
            captureBuilder.set(CaptureRequest.LENS_FOCAL_LENGTH, 26.0f);
            captureBuilder.set(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF);
            captureBuilder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH); // 保持闪光灯开启
            float zoomLevel = 2.0f; // 2倍放大
            setZoom(captureBuilder, zoomLevel);

            mCaptureSession.capture(captureBuilder.build(), new CameraCaptureSession.CaptureCallback() {
                @Override
                public void onCaptureCompleted(@NonNull CameraCaptureSession session, @NonNull CaptureRequest request, @NonNull TotalCaptureResult result) {
                    super.onCaptureCompleted(session, request, result);
                    handler.post(new Runnable() {
                        @Override
                        public void run() {
                            imageCount++;
                            Log.d(TAG, "run: 次数:" + imageCount);
                            progressStatus = imageCount;
                            progressBar.setProgress(progressStatus);
                            float percentage = ((float) progressStatus / TOTAL_IMAGES) * 100;
                            tv_show_progress.setText("进度: " + String.format("%.2f%%", percentage));
                            if (imageCount < TOTAL_IMAGES) {
                                captureImages(); // 继续捕获图像
                            } else {
                                // 图像捕获完成，启用按钮
                                runOnUiThread(new Runnable() {
                                    @Override
                                    public void run() {
//                                        btn1.setEnabled(true);
//                                        btn2.setEnabled(true);
                                        startPreview(); // 启动预览模式
                                    }
                                });
                            }
                        }
                    });
                }

                @Override
                public void onCaptureFailed(@NonNull CameraCaptureSession session, @NonNull CaptureRequest request, @NonNull CaptureFailure failure) {
                    super.onCaptureFailed(session, request, failure);
                    Log.e(TAG, "Capture failed: " + failure.getReason());
                }
            }, null);
        } catch (CameraAccessException e) {
            throw new RuntimeException(e);
        }
    }


    // 启动预览模式
    private void startPreview() {
        try {
            Surface previewSurface = previewHolder.getSurface();
            CaptureRequest.Builder previewRequestBuilder = mCameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            previewRequestBuilder.addTarget(previewSurface);
            previewRequestBuilder.set(CaptureRequest.SENSOR_SENSITIVITY, 20);
            previewRequestBuilder.set(CaptureRequest.SENSOR_EXPOSURE_TIME, 10000000L);
            previewRequestBuilder.set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_OFF);
            previewRequestBuilder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF);
            previewRequestBuilder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF);
//            previewRequestBuilder.set(CaptureRequest.LENS_FOCAL_LENGTH, 26.0f);
            previewRequestBuilder.set(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF);
            previewRequestBuilder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH); // 开启闪光灯
            float zoomLevel = 2.0f; // 2倍放大
            setZoom(previewRequestBuilder, zoomLevel);
            mCaptureSession.setRepeatingRequest(previewRequestBuilder.build(), null, handler);
        } catch (CameraAccessException e) {
            e.printStackTrace();
        }
    }



    private void updateReferenceValues() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("录入监测值");

        final View customLayout = getLayoutInflater().inflate(R.layout.dialog_reference_values, null);
        builder.setView(customLayout);

        final EditText inputTotalPhosphorus = customLayout.findViewById(R.id.input_total_phosphorus);
        final EditText inputAmmoniaNitrogen = customLayout.findViewById(R.id.input_ammonia_nitrogen);
        final EditText inputPotassiumPermanganate = customLayout.findViewById(R.id.input_potassium_permanganate);

        // Set existing values as default values
        inputTotalPhosphorus.setText(String.valueOf(selectedItem.getReferenceTotalPhosphorus()));
        inputAmmoniaNitrogen.setText(String.valueOf(selectedItem.getReferenceAmmoniaNitrogen()));
        inputPotassiumPermanganate.setText(String.valueOf(selectedItem.getReferencePotassiumPermanganate()));

        builder.setPositiveButton("确定", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                float referenceTotalPhosphorus = Float.parseFloat(inputTotalPhosphorus.getText().toString());
                float referenceAmmoniaNitrogen = Float.parseFloat(inputAmmoniaNitrogen.getText().toString());
                float referencePotassiumPermanganate = Float.parseFloat(inputPotassiumPermanganate.getText().toString());

                selectedItem.setReferenceTotalPhosphorus(referenceTotalPhosphorus);
                selectedItem.setReferenceAmmoniaNitrogen(referenceAmmoniaNitrogen);
                selectedItem.setReferencePotassiumPermanganate(referencePotassiumPermanganate);

                displayItemInfo(selectedItem);
            }
        });

        builder.setNegativeButton("取消", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                dialog.cancel();
            }
        });

        builder.show();
    }


    private void displayItemInfo(Item item) {
        itemInfo.setText("Item 信息: " + item.getName() +
                "\n总磷含量: " + item.getTotalPhosphorus() +
                "\n氨氮含量: " + item.getAmmoniaNitrogen() +
                "\n高锰酸盐含量: " + item.getPotassiumPermanganate() +
                "\n"+
                "\n总磷监测值: " + item.getReferenceTotalPhosphorus() +
                "\n氨氮监测值: " + item.getReferenceAmmoniaNitrogen() +
                "\n高锰酸盐指数监测值:" + item.getReferencePotassiumPermanganate());
        itemInfo.setVisibility(View.VISIBLE);
    }

    private void renameItem(final int position) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("重命名");

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        builder.setView(input);

        builder.setPositiveButton("确定", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                items.get(position).setName(input.getText().toString());
                adapter.notifyDataSetChanged();
                refreshItemList();
            }
        });
        builder.setNegativeButton("取消", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                dialog.cancel();
            }
        });

        builder.show();
    }

    private void deleteItem(int position) {
        items.remove(position);
        adapter.notifyDataSetChanged();
        refreshItemList();
    }

    private void addItem() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("添加新项目");

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        builder.setView(input);

        builder.setPositiveButton("确定", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                items.add(new Item(input.getText().toString(), 0, 0, 0));
                adapter.notifyDataSetChanged();
                refreshItemList();
            }
        });
        builder.setNegativeButton("取消", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                dialog.cancel();
            }
        });

        builder.show();
    }


    private void refreshItemList() {
        List<String> itemNames = new ArrayList<>();
        for (Item item : items) {
            itemNames.add(item.getName());
        }
        adapter.clear();
        adapter.addAll(itemNames);
        adapter.notifyDataSetChanged();
    }

    // 设置 ImageReader
    private void setupImageReader() {
        int imageWidth = 1920;
        int imageHeight = 1080;
        int maxImages = 20;
        imageReader = ImageReader.newInstance(imageWidth, imageHeight, ImageFormat.YUV_420_888, maxImages);
        imageReader.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
            @Override
            public void onImageAvailable(ImageReader reader) {
                if (imageCount < TOTAL_IMAGES) {
                    Image image = reader.acquireNextImage();
                    if (image != null) {
                        try {
                            processImage(image);
                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }finally {
                            image.close();
                        }
                    }
                }
            }
        }, null);
    }

    // 处理图像方法
    private void processImage(Image image) throws IOException {
        ImageProcessor imageProcessor = new ImageProcessor();
        Bitmap noProcessed_bitmap= ImageUtils.YUV_420_888toBitmap(image);
        Bitmap bitmapWithGaussBlur = GaussianBlurProcessor.applyGaussianBlur(noProcessed_bitmap,5);
//        Bitmap final_bitmap = ImageUtils.applyAffineTransform(bitmapWithGaussBlur, transform);
//        Bitmap final_bitmap = ImageUtils.rotateBitmap(bitmapWithGaussBlur, angle);

        imageProcessor.processImageAsync(bitmapWithGaussBlur, new ImageProcessor.TaskListener() {
            @Override
            public void onTaskCompleted(Result result) {
                if (result != null) {
                    Log.d(TAG, "正在得到数据: " + result.rgbSumValues[400]);
                    // 将结果添加到缓冲区
                    imageBuffer.add(result.rgbSumValues);
//                    imageBuffer.add(result.rgbRealSumValues);

//                    selectedItem.setNewSpec(noSampleSpec);       //添加无样品强度谱
//                    selectedItem.addImageBuffer(result.rgbSumValues);  //添加样品强度谱

                    processedImageCount++; // 增加已处理图像计数
                    Log.d(TAG, "onTaskCompleted: 计数："+processedImageCount);
                    // 检查是否所有图像都已处理完
                    if (processedImageCount+1 == TOTAL_IMAGES) {
                        Log.d(TAG, "onTaskCompleted: 我在执行");
                        // 所有图像处理完成后，计算平均值
                        SampleSpec = imageBuffer.calculateAverage();
//                        Log.d(TAG, "run: 平均值:" + SampleSpec[400]);
                        // 在此处对SampleSpec进行互相关计算
                        // 创建 CrossCorrelation 对象
//                        crossCorrelation = new CrossCorrelation(noSampleSpec);
                        // 进行互相关补偿
                        compensated_SampleSpec = crossCorrelation.compensate(SampleSpec);

                        // 根据选择的参数存储相除结果
                        int selectedRadioButtonId = radioGroup.getCheckedRadioButtonId();
                        RadioButton selectedRadioButton = findViewById(selectedRadioButtonId);
                        String parameter = selectedRadioButton.getText().toString();

                        // 强度保存
                        float[] sampleIntensity = new float[SampleSpec.length];
                        for (int i = 0; i < SampleSpec.length; i++) {
//                            sampleIntensity[i] = SampleSpec[i];
                            sampleIntensity[i] = compensated_SampleSpec[i];
                        }

                        //最终结果保存
                        float[] resultArray = new float[SampleSpec.length];
                        for (int i = 0; i < SampleSpec.length; i++) {
                            if (noSampleSpec[i]>=1){
                                resultArray[i] = compensated_SampleSpec[i] / noSampleSpec[i];
                            }else {
                                resultArray[i] = 1;
                            }
                        }

                        if (selectedItem != null) {
                            selectedItem.setTime(System.currentTimeMillis());
                            switch (parameter) {
                                case "总磷":
                                    selectedItem.setTotalPhosphorus_spec(resultArray);
                                    selectedItem.setTP_intensity(sampleIntensity);
                                    updataInfo(selectedItem.getReferenceTotalPhosphorus(),selectedItem.getTotalPhosphorus_spec());
                                    Log.d(TAG, "onTaskCompleted: 我在更新数据");
                                    break;
                                case "氨氮":
                                    selectedItem.setAmmoniaNitrogen_spec(resultArray);
                                    selectedItem.setAN_intensity(sampleIntensity);
                                    updataInfo(selectedItem.getReferenceAmmoniaNitrogen(),selectedItem.getAmmoniaNitrogen_spec());
                                    break;
                                case "高锰酸盐":
                                    selectedItem.setPotassiumPermanganate_spec(resultArray);
                                    selectedItem.setPP_intensity(sampleIntensity);
                                    updataInfo(selectedItem.getReferencePotassiumPermanganate(),selectedItem.getPotassiumPermanganate_spec());
                                    break;
                            }
                        }
                        // 启用按钮
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                btn1.setEnabled(true);
                                btn2.setEnabled(true);
                            }
                        });
                    }
            } else {
                    Log.e(TAG, "Failed to process image");
                }
            }
        });
    }


    private void updataInfo(float ref_value,float[] specArray) {
        // 获取当前选中的 RadioButton
        int selectedRadioButtonId = radioGroup.getCheckedRadioButtonId();
        RadioButton selectedRadioButton = findViewById(selectedRadioButtonId);
        String parameter = selectedRadioButton.getText().toString();
        // 截取 specArray 的 450 到 650 索引范围的数据
        int startIndex = 350;
        int endIndex = 450;
        float[] croppedSpecArray = new float[endIndex - startIndex];
        System.arraycopy(specArray, startIndex, croppedSpecArray, 0, endIndex - startIndex);
        // 图表显示的数据
        float[] show_croppedSpecArray = new float[500 - 300];
        System.arraycopy(specArray, 300, show_croppedSpecArray, 0, 200);

        // 创建 JSON 数据
        JSONObject json = new JSONObject();
        try {
            json.put("parameter", parameter);
            json.put("RefTP",ref_value);
            JSONArray jsonArray = new JSONArray();
            for (float value : croppedSpecArray) {
                jsonArray.put(value);
            }
            json.put("specArray", jsonArray);
        } catch (Exception e) {
            e.printStackTrace();
        }
        // 异步任务发送数据到服务器
        new UpdateInfoTask(json).execute(parameter, ref_value, croppedSpecArray);

        // 使用 ChartHelper 显示图表
        chartHelper_spec.displayGraph(show_croppedSpecArray, parameter, (float) 0, (float) 1.2, 300);
        chartHelper_sample.displayGraph(SampleSpec,parameter,0,200,0);
    }

     class UpdateInfoTask extends AsyncTask<Object, Void, String> {
        private JSONObject json;


        public UpdateInfoTask(JSONObject json) {
            this.json = json;
        }



        @Override
        protected String doInBackground(Object... params) {
            String parameter = (String) params[0];
            float RefValue = (float) params[1];
            float[] data = (float[]) params[2];
            return sendDataToServer(parameter, RefValue, data);
        }

        @Override
        protected void onPostExecute(String result) {
            if (result == null || result.equals("-1")) {
                // 如果服务器没有响应或者返回默认值，处理逻辑
                Toast.makeText(getApplicationContext(), "服务器无响应，返回默认值 -1", Toast.LENGTH_SHORT).show();
            }
                Log.d("NetworkDebug", "服务器响应: " + result);
                // 更新 UI
                if (result != null || result == "-1") {
                    try {
                        // 尝试解析响应为 JSONObject
                        JSONObject jsonResponse;
                        float value;
                        try {
                            jsonResponse = new JSONObject(result);
                            value = (float) jsonResponse.getDouble("value");
                        } catch (JSONException e) {
                            // 如果解析失败，可能是简单的数值响应
                            value = Float.parseFloat(result);
                            Log.d(TAG, "onPostExecute: 值为");
                        }

                        // 根据选择的参数更新 Item 属性
                        if (selectedItem != null) {
                            int selectedRadioButtonId = radioGroup.getCheckedRadioButtonId();
                            RadioButton selectedRadioButton = findViewById(selectedRadioButtonId);
                            String parameter = selectedRadioButton.getText().toString();
                            Log.d(TAG, "onPostExecute: 响应为："+parameter+":"+result);
                            // 显示 Toast 消息
                            Toast.makeText(getApplicationContext(), "数据更新成功！", Toast.LENGTH_SHORT).show();

                            switch (parameter) {
                                case "总磷":
                                    selectedItem.setTotalPhosphorus(value);
                                    break;
                                case "氨氮":
                                    selectedItem.setAmmoniaNitrogen(value);
                                    break;
                                case "高锰酸盐":
                                    selectedItem.setPotassiumPermanganate(value);
                                    break;
                            }

                            // 判断开关是否打开，只有在打开的情况下才上传数据
                            if (uploadSwitch.isChecked()) {
                                // 开关打开，执行上传操作
                                new UpdateItemToServerTask(selectedItem).execute();
                                incrementUploadCount();  // 更新上传计数
                            }else {
                                Toast.makeText(getApplicationContext(), "数据上传功能未启用！", Toast.LENGTH_SHORT).show();
                            }
                            // 更新显示的 Item 信息
                            displayItemInfo(selectedItem);
                            // 将当前的 item 数据存储到数据库中
                            new Thread(new Runnable() {
                                @Override
                                public void run() {
                                    ItemDatabase db = ItemDatabase.getInstance(getApplicationContext());
                                    db.itemDao().insert(selectedItem);
                                }
                            }).start();
                        }

                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                btn1.setEnabled(true);
                                btn2.setEnabled(true);
                            }
                        });

                    } catch (Exception e) {
                        e.printStackTrace();
                    }

                }
//            }



        }

        // 解析服务器响应 提取方括号中的数据
        private String parseServerResponse(String response) {
            int startIndex = response.indexOf('[');
            int endIndex = response.indexOf(']');
            if (startIndex != -1 && endIndex != -1 && endIndex > startIndex) {
                String dataInsideBrackets = response.substring(startIndex + 1, endIndex).trim();
                // 将提取的数据转换为浮点数
                double value = Double.parseDouble(dataInsideBrackets);
                // 保留两位小数
                return String.format(Locale.US, "%.3f", value);
            }
            return "解析错误";
        }

        // 重试机制
        private String sendDataToServer(String parameter, float refValue, float[] data) {
            final int maxRetries = 3;
            int attempt = 0;
            while (attempt < maxRetries) {
                try {
                    URL url = getRightUrl(parameter);
                    HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("POST");
                    conn.setRequestProperty("Content-Type", "application/json; utf-8");
                    conn.setRequestProperty("Accept", "application/json");
                    conn.setDoOutput(true);
                    conn.setConnectTimeout(3000);
                    conn.setReadTimeout(3000);

                    JSONObject jsonObject = new JSONObject();
                    JSONArray jsonArray = new JSONArray();
                    for (float value : data) {
                        jsonArray.put(value);
                    }
                    // 获取数组的长度
                    int arrayLength = jsonArray.length();
                    System.out.println("Array Length: " + arrayLength);

                    jsonObject.put("RefTP", refValue);
                    jsonObject.put("features", jsonArray);

                    String jsonInputString = jsonObject.toString();
                    try (OutputStream os = conn.getOutputStream()) {
                        byte[] input = jsonInputString.getBytes("utf-8");
                        os.write(input, 0, input.length);
                    }

                    int responseCode = conn.getResponseCode();
                    if (responseCode == HttpURLConnection.HTTP_OK) {
                        StringBuilder response = new StringBuilder();
                        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "utf-8"))) {
                            String responseLine;
                            while ((responseLine = br.readLine()) != null) {
                                response.append(responseLine.trim());
                            }
                        }
                        Log.d("ServerResponse", "Response: " + response.toString()); // 添加日志记录服务器响应
                        return parseServerResponse(response.toString());
                    } else {
                        Log.e("ServerResponse", "Error: " + responseCode); // 添加日志记录错误响应
//                        return "Error: " + responseCode;
                        return "-1"; // 达到最大重试次数后返回默认值
                    }
                } catch (Exception e) {
                    Log.e("ServerResponse", "Exception: " + e.getMessage()); // 添加日志记录异常
                    attempt++;
                    if (attempt >= maxRetries) {
//                        return "Error: " + e.getMessage();
                        return "-1"; // 达到最大重试次数后返回默认值

                    }
                }
            }
            return "Error: Unable to connect after " + maxRetries + " attempts.";
        }

        // 获取服务器地址
        private URL getRightUrl(String parameter) throws MalformedURLException {
            URL url_temp = null;
            if (Objects.equals(parameter, "总磷")) {
                url_temp = new URL("http://47.108.141.140:6000/knn"); // 替换为你的服务器 URL
            }
            if (Objects.equals(parameter, "氨氮")) {
                url_temp = new URL("http://47.108.141.140:6000/andan"); // 替换为你的服务器 URL
            }
            if (Objects.equals(parameter, "高锰酸盐")) {
                url_temp = new URL("http://47.108.141.140:6000/gmsy"); // 替换为你的服务器 URL
            }

            return url_temp;
        }
    }


    // 新的异步任务，用于上传 selectedItem 到服务器
     class UpdateItemToServerTask extends AsyncTask<Void, Void, String> {
        private Item selectedItem;

        public UpdateItemToServerTask(Item selectedItem) {
            this.selectedItem = selectedItem;
        }

        @Override
        protected String doInBackground(Void... voids) {
            JSONObject selectedItemJson = convertItemToJson(selectedItem);
            // 将 JSON 数据发送到服务器
            return sendDataToServer2(selectedItemJson);
        }

        @Override
        protected void onPostExecute(String result) {
            // 处理服务器的响应
            if (result != null) {
                Log.d("NetworkDebug", "服务器响应: " + result);
                Toast.makeText(getApplicationContext(), "Item 已成功上传到服务器", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(getApplicationContext(), "上传失败，请重试", Toast.LENGTH_SHORT).show();
            }
        }
    }

    // 将 selectedItem 转换为 JSON 格式的方法
    private JSONObject convertItemToJson(Item item) {
        JSONObject json = new JSONObject();
        try {
            json.put("id", item.getId());
            json.put("name", item.getName());
            json.put("totalPhosphorus", item.getTotalPhosphorus());
            json.put("ammoniaNitrogen", item.getAmmoniaNitrogen());
            json.put("potassiumPermanganate", item.getPotassiumPermanganate());
            json.put("referenceTotalPhosphorus", item.getReferenceTotalPhosphorus());
            json.put("referenceAmmoniaNitrogen", item.getReferenceAmmoniaNitrogen());
            json.put("referencePotassiumPermanganate", item.getReferencePotassiumPermanganate());
            // 将 float 数组转换为 JSON 数组
            json.put("totalPhosphorus_spec", new JSONArray(item.getTotalPhosphorus_spec()));
            json.put("ammoniaNitrogen_spec", new JSONArray(item.getAmmoniaNitrogen_spec()));
            json.put("potassiumPermanganate_spec", new JSONArray(item.getPotassiumPermanganate_spec()));
            json.put("tp_intensity", new JSONArray(item.getTP_intensity()));
            json.put("an_intensity", new JSONArray(item.getAN_intensity()));
            json.put("pp_intensity", new JSONArray(item.getPP_intensity()));
            json.put("time", item.getTime());
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return json;
    }





    private void incrementUploadCount() {
        uploadCount++;
        updateUploadCountText();
    }

    private void updateUploadCountText() {
        uploadCountText.setText("上传次数: " + uploadCount);
    }

    // 发送数据到服务器的方法
    private String sendDataToServer2(JSONObject json) {
        HttpURLConnection urlConnection = null;
        BufferedReader reader = null;
        String response = null;

        try {
            // 指定服务器的 URL
//            URL url = new URL("");
            URL url = new URL("http://47.108.141.140:3000/api/UploadData"); // 替换为你的服务器数据上传地址
            urlConnection = (HttpURLConnection) url.openConnection();

            // 配置连接
            urlConnection.setRequestMethod("POST");
            urlConnection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            urlConnection.setRequestProperty("Accept", "application/json");
            urlConnection.setDoOutput(true);  // 允许输出数据

            // 发送 JSON 数据到服务器
            OutputStream os = urlConnection.getOutputStream();
            BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(os, "UTF-8"));
            writer.write(json.toString());
            writer.flush();
            writer.close();
            os.close();

            // 获取响应代码
            int responseCode = urlConnection.getResponseCode();
            if (responseCode == HttpURLConnection.HTTP_OK) {
                // 读取服务器响应
                InputStream inputStream = urlConnection.getInputStream();
                StringBuilder stringBuilder = new StringBuilder();
                if (inputStream != null) {
                    reader = new BufferedReader(new InputStreamReader(inputStream));
                    String line;
                    while ((line = reader.readLine()) != null) {
                        stringBuilder.append(line).append("\n");
                    }
                    response = stringBuilder.toString();
                }
            } else {
                Log.e("NetworkError", "服务器返回错误代码: " + responseCode);
            }
        } catch (Exception e) {
            Log.e("NetworkError", "发送数据到服务器失败: ", e);
        } finally {
            // 关闭连接
            if (urlConnection != null) {
                urlConnection.disconnect();
            }
            if (reader != null) {
                try {
                    reader.close();
                } catch (IOException e) {
                    Log.e("NetworkError", "关闭 reader 失败: ", e);
                }
            }
        }
        return response;  // 返回服务器响应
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

    // 关闭摄像头
    private void closeCamera() {
        if (mCaptureSession != null) {
            mCaptureSession.close();
            mCaptureSession = null;
        }
        if (mCameraDevice != null) {
            mCameraDevice.close();
            mCameraDevice = null;
        }
    }


}
