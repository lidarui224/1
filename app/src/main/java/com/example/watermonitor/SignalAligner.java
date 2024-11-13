package com.example.watermonitor;

import android.util.Log;

public class SignalAligner {
    // 定义固定位置
    private static final int FIXED_X_POSITION = 400;
    private static final float FIXED_Y_POSITION = 48.0f;  // 新增固定的 y 方向目标质心位置
    private static final String TAG = "shift";

    /**
     * 计算给定信号在 x 方向上的质心位置
     *
     * @param signal 输入信号数组
     * @return 质心位置
     */
    private int calculateCentroidX(float[] signal) {
        float sum = 0;
        float weightedSum = 0;
        for (int i = 0; i < signal.length; i++) {
            weightedSum += i * signal[i];
            sum += signal[i];
        }
        return (int) Math.round(weightedSum / sum);
    }

    /**
     * 计算给定信号在 y 方向上的质心（平均值）
     *
     * @param signal 输入信号数组
     * @return y 方向质心位置
     */
    private float calculateCentroidY(float[] signal) {
        float sum = 0;
        for (float value : signal) {
            sum += value;
        }
        return sum / signal.length;
    }

    /**
     * 将信号的质心对齐到固定位置
     *
     * @param signal 输入信号数组
     * @return 对齐后的信号数组
     */
    public float[] alignToCentroid(float[] signal) {
        // 计算 x 和 y 方向上的质心位置
        int centroidX = calculateCentroidX(signal);
        float centroidY = calculateCentroidY(signal);

        // 计算 x 和 y 方向上的平移量
        int shiftAmountX = FIXED_X_POSITION - centroidX;
        float shiftAmountY = FIXED_Y_POSITION - centroidY;

        Log.d(TAG, "XCentroid: x方向质心: " + centroidX);
        Log.d(TAG, "YCentroid: Y方向质心: " + centroidY);
        Log.d(TAG, "alignToCentroid: x方向偏移大小: " + shiftAmountX);
        Log.d(TAG, "alignToCentroid: y方向偏移大小: " + shiftAmountY);

        // 创建修复后的信号数组
        float[] alignedSignal = new float[signal.length];

        // 平移信号
        for (int i = 0; i < signal.length; i++) {
            int shiftedIndex = (i + shiftAmountX) % signal.length;
            if (shiftedIndex < 0) {
                shiftedIndex += signal.length; // 处理负索引的情况
            }
            // 在 y 方向应用平移，将每个值加上 shiftAmountY
            alignedSignal[shiftedIndex] = signal[i] + shiftAmountY;
            alignedSignal[shiftedIndex] = signal[i] ;
        }

        return alignedSignal;
    }
}
