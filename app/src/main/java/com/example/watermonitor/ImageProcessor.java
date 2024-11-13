package com.example.watermonitor;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.media.Image;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;

import androidx.annotation.NonNull;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;


public class ImageProcessor {

    private static final String TAG = "ImageProcessor";
    private static final String SERVER_URL = "http://47.108.141.140:8080/api/image/correct"; // 替换为服务器URL
    private static final int START_ROW = 951;
    private static final int END_ROW = 1250;
//    private static final int START_ROW = 10;
//    private static final int END_ROW = 1900;

    private static final int IMAGE_WIDTH = 1920;
    private static final int IMAGE_HEIGHT = 1080;
    rgbchannel rgb = new rgbchannel();
    private double[] R_luminanceValues = rgb.getRValues();
    private double[] G_luminanceValues = rgb.getGValues();
    private double[] B_luminanceValues = rgb.getBValues();
    // ImageProcessor 类的构造方法，这里不需要参数，因为它只是一个简单的工具类

    // 定义 processImage 方法来处理 Image 对象
    public interface TaskListener {
        void onTaskCompleted(Result result);
    }


    public void processImageAsync(Bitmap bitmap, TaskListener listener) {
        new ProcessImageTask(listener).execute(bitmap);
    }
    private class ProcessImageTask extends AsyncTask<Bitmap, Void, Result> {
        private final TaskListener listener;

        public ProcessImageTask(TaskListener listener) {
            this.listener = listener;
        }
        @Override
        protected Result doInBackground(Bitmap... bitmaps) {
            if (bitmaps.length == 0) {
                return null;
            }
            Bitmap bitmap = bitmaps[0];
            try {
                return processImage(bitmap);
            } catch (IOException e) {
                e.printStackTrace();
                return null;
            }
        }

        @Override
        protected void onPostExecute(Result result) {
            super.onPostExecute(result);
            if (listener != null) {
                listener.onTaskCompleted(result);
            }
        }

        private Result processImage(Bitmap bitmap) throws IOException {
            float[][] rgb_and_sum_values;
            float[] rgb_sum_values = new float[0];
            float[] r_values = new float[0];
            float[] g_values = new float[0];
            float[] b_values = new float[0];
            float[] rgb_real_sum_values = new float[0];
            if (bitmap != null) {
                if (bitmap.getWidth() != IMAGE_WIDTH || bitmap.getHeight() != IMAGE_HEIGHT) {
                    Log.e(TAG, "Unexpected image size");
                    return null;
                }

//                Bitmap bitmap = ImageUtils.YUV_420_888toBitmap(image);



                rgb_and_sum_values = calculate_rgb_sum(bitmap);  //图像压缩为一维数据
                r_values = rgb_and_sum_values[0];
                g_values = rgb_and_sum_values[1];
                b_values = rgb_and_sum_values[2];
                rgb_sum_values = rgb_and_sum_values[3];
                rgb_real_sum_values = rgb_and_sum_values[4];

                return new Result(rgb_sum_values, bitmap,r_values,g_values,b_values,rgb_real_sum_values);
            }
           return null;
        }



    }


    //将bitmap转换为字节数组
    private byte[] bitmapToByteArray(Bitmap bitmap) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, baos); // 将Bitmap压缩成JPEG格式
        return baos.toByteArray();
    }


    private float[][] calculate_rgb_sum(Bitmap bitmap) {
        // 初始化存储R、G、B通道值的二维数组
        int width = bitmap.getHeight();
        int height = bitmap.getWidth();
//        Log.d(TAG, "calculate_rgb_sum: 高度"+height);
//        Log.d(TAG, "calculate_rgb_sum: 宽度"+width);
        int[][] rChannelValues = new int[END_ROW - START_ROW + 1][width];
        int[][] rChannelFilteredValues;
        int[][] gChannelValues = new int[END_ROW - START_ROW + 1][width];
        int[][] gChannelFilteredValues;
        int[][] bChannelValues = new int[END_ROW - START_ROW + 1][width];
        int[][] bChannelFilteredValues;
        float[] r_values;
        float[] g_values;
        float[] b_values;
        float[] r_RealValues;
        float[] g_RealValues;
        float[] b_RealValues;


        // 遍历指定行范围
        for (int row = START_ROW; row <= END_ROW; row++) {
            // 确保不读取超出数组边界的数据
            if (row >= height) {
                Log.e(TAG, "Image data is not large enough for the given row");
                break;
            }

            // 遍历当前行的每个像素
            for (int col = 0; col < width; col++) {
                // 获取像素值
                int pixel = bitmap.getPixel(row,col);
                //存储位置  正常是反的
                int position = width-1-col;

                // 读取R、G、B通道的值
                int rValue = (pixel >> 16) & 0xFF;
                int gValue = (pixel >> 8) & 0xFF;
                int bValue = pixel & 0xFF;

                // 存储到对应的二维数组中
                rChannelValues[row - START_ROW][position] = rValue;
                gChannelValues[row - START_ROW][position] = gValue;
                bChannelValues[row - START_ROW][position] = bValue;
            }
        }

        // 进行滤波操作
        rChannelFilteredValues = applyMeanFilter(rChannelValues, 3);
        gChannelFilteredValues = applyMeanFilter(gChannelValues, 3);
        bChannelFilteredValues = applyMeanFilter(bChannelValues, 3);

        // 计算每列的平均值
        r_values = averageEachColumn(rChannelFilteredValues);
        g_values = averageEachColumn(gChannelFilteredValues);
        b_values = averageEachColumn(bChannelFilteredValues);

        // 创建一个新的数组来存储映射后的光度值
        r_RealValues = new float[r_values.length];
        g_RealValues = new float[g_values.length];
        b_RealValues = new float[b_values.length];
        // 将r_values中的每个值映射为光度值
        for (int i = 0; i < r_values.length; i++) {
            int pixelValue_r = (int) r_values[i];
            int pixelValue_g = (int) g_values[i];
            int pixelValue_b = (int) b_values[i];
            if (pixelValue_r >= 0 && pixelValue_r <= 255) {
                r_RealValues[i] = (float) R_luminanceValues[pixelValue_r];
                g_RealValues[i] = (float) G_luminanceValues[pixelValue_g];
                b_RealValues[i] = (float) B_luminanceValues[pixelValue_b];
//                Log.d(TAG, "calculate_rgb_sum: 值"+luminanceMappedValues[i]);
            } else {
                Log.e(TAG, "Pixel value out of range: " + pixelValue_r);
            }
        }



        // 计算RGB通道的加和值

        float[] temp1 = addArrays(r_RealValues, g_RealValues, b_RealValues);
        float[] rgbRealSumValues = RemoveNoise(temp1,5);

        // 滤波 加和
        float[] temp2 = addArrays(r_values, g_values, b_values);
        float[] rgbSumValues = RemoveNoise(temp2,5);

        // 返回封装好的结果
        return new float[][]{r_values,g_values,b_values,rgbSumValues,rgbRealSumValues};
    }



    //去噪
    private float[] RemoveNoise(float[] rgbSumValues, int windowSize) {
        // 边界条件检查
        if (windowSize <= 0 || rgbSumValues == null || rgbSumValues.length < windowSize) {
            throw new IllegalArgumentException("Invalid window size or input array");
        }

        float[] smoothedValues = new float[rgbSumValues.length];
        int halfWindow = windowSize / 2;

        // 应用移动平均法
        for (int i = 0; i < rgbSumValues.length; i++) {
            float sum = 0;
            int count = 0;

            // 窗口范围从 i - halfWindow 到 i + halfWindow
            for (int j = -halfWindow; j <= halfWindow; j++) {
                int index = i + j;
                // 检查索引是否在有效范围内
                if (index >= 0 && index < rgbSumValues.length) {
                    sum += rgbSumValues[index];
                    count++;
                }
            }

            // 计算平均值
            smoothedValues[i] = sum / count;
        }

        return smoothedValues;
    }



    public static int[][] applyMeanFilter(int[][] ChannelValues, int filterSize) {
        if (filterSize % 2 == 0) {
            throw new IllegalArgumentException("Filter size must be odd.");
        }
        int halfSize = filterSize / 2;
        int height = ChannelValues.length;
        int width = ChannelValues[0].length;

        // 创建一个新数组来存储滤波后的值
        int[][] filteredValues = new int[height][width];

        for (int row = halfSize; row < height - halfSize; row++) {
            for (int col = halfSize; col < width - halfSize; col++) {
                int sum = 0;
                for (int i = -halfSize; i <= halfSize; i++) {
                    for (int j = -halfSize; j <= halfSize; j++) {
                        // 注意：这里需要处理边界条件，确保索引不会越界
                        int newRow = row - i;
                        int newCol = col - j;
                        if (newRow >= 0 && newRow < height && newCol >= 0 && newCol < width) {
                            sum += ChannelValues[newRow][newCol];
                        }
                    }
                }
                filteredValues[row - halfSize][col - halfSize] = sum / (filterSize * filterSize);
            }
        }

        // 边缘像素未被处理，如果需要，可以添加额外的逻辑来处理它们

        // 返回滤波后的数组
        return filteredValues;
    }



    public static float[] averageEachColumn(int[][] rChannelFilteredValues) {
        if (rChannelFilteredValues == null || rChannelFilteredValues.length == 0 || rChannelFilteredValues[0].length == 0) {
            throw new IllegalArgumentException("The matrix must have at least one row and one column.");
        }
        int width = rChannelFilteredValues[0].length; // 列数（假设所有行都有相同的列数）
        float[] columnAverages = new float[width];

        for (int col = 0; col < width; col++) {
            int sum = 0;
            for (int row = 0; row < rChannelFilteredValues.length; row++) {
                sum += rChannelFilteredValues[row][col];
            }
            columnAverages[col] = (float) sum / rChannelFilteredValues.length;
        }

        return columnAverages;
    }


    public static float[] addArrays(float[] array1, float[] array2, float[] array3) {
        if (array1 == null || array2 == null || array3 == null) {
            throw new IllegalArgumentException("All arrays must not be null");
        }

        if (array1.length != array2.length || array2.length != array3.length) {
            throw new IllegalArgumentException("All arrays must have the same length");
        }

        int length = array1.length;
        float[] result = new float[length];

        for (int i = 0; i < length; i++) {
//            result[i] = (float) (0.3*array1[i] + 0.5*array2[i] + 0.2*array3[i]);
            result[i] = (float) (0.48*array1[i] + 0.48*array2[i] + 0.48*array3[i]);
        }

        return result;
    }



}

