/*
 * Copyright (C) 2015-2016 Willi Ye <williye97@gmail.com>
 *
 * This file is part of Kernel Adiutor.
 *
 * Kernel Adiutor is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Kernel Adiutor is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Kernel Adiutor.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package com.smartpack.kernelmanager.views;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.os.Bundle;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.View;

import com.smartpack.kernelmanager.R;
import com.smartpack.kernelmanager.utils.Utils;
import com.smartpack.kernelmanager.utils.ViewUtils;

import java.util.ArrayList;

/**
 * Created by willi on 09.01.16.
 */
public class XYGraph extends View {

    private final Paint mPaintLine, mPaintEdge, mPaintGraph, mPaintGraphStroke;
    private final Path mPathGraph, mPathStroke;
    private final boolean mEdgeVisible;
    private final int mGraphColor;
    private int mLastHeight = -1;
    private int state = 1;
    private ArrayList<Integer> mPercentages = new ArrayList<>();

    public XYGraph(Context context) {
        this(context, null);
    }

    public XYGraph(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public XYGraph(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);

        mPaintLine = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintEdge = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintGraph = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPaintGraphStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        mPathGraph = new Path();
        mPathStroke = new Path();

        mPaintEdge.setStyle(Paint.Style.STROKE);

        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.XYGraph, defStyleAttr, 0);

        int accentColor = ViewUtils.getThemeAccentColor(getContext());
        int lineColor = a.getColor(R.styleable.XYGraph_linecolor, accentColor);
        mPaintLine.setColor(Color.argb(36, Color.red(lineColor), Color.green(lineColor), Color.blue(lineColor)));
        int edgeColor = a.getColor(R.styleable.XYGraph_edgecolor, accentColor);
        mPaintEdge.setColor(Color.argb(85, Color.red(edgeColor), Color.green(edgeColor), Color.blue(edgeColor)));
        mPaintEdge.setStrokeWidth(a.getDimension(R.styleable.XYGraph_edgestrokewidth,
                getResources().getDimension(R.dimen.xygraph_edge_stroke_width)));

        mGraphColor = a.getColor(R.styleable.XYGraph_graphcolor, accentColor);

        mPaintGraphStroke.setColor(mGraphColor);
        mPaintGraphStroke.setStyle(Paint.Style.STROKE);
        mPaintGraphStroke.setStrokeCap(Paint.Cap.ROUND);
        mPaintGraphStroke.setStrokeJoin(Paint.Join.ROUND);
        float strokeWidth = a.getDimension(R.styleable.XYGraph_graphstrokewidth,
                getResources().getDimension(R.dimen.xygraph_graph_stroke_width));
        mPaintGraphStroke.setStrokeWidth(Math.max(strokeWidth, getResources().getDisplayMetrics().density * 2f));

        mPaintGraph.setColor(Color.argb(110, Color.red(mGraphColor), Color.green(mGraphColor), Color.blue(mGraphColor)));
        mPaintGraph.setStyle(Paint.Style.FILL);
        mPathGraph.setFillType(Path.FillType.EVEN_ODD);

        mEdgeVisible = a.getBoolean(R.styleable.XYGraph_edgevisibile, true);

        a.recycle();
    }

    public void addPercentage(int percentage) {
        int clamped = Math.max(0, Math.min(100, percentage));
        mPercentages.add(clamped);
        if (mPercentages.size() > 25) {
            mPercentages.remove(0);
        }
        state++;
        if (state > 4) {
            state = 1;
        }
        invalidate();
    }

    public void clear() {
        mPercentages.clear();
        state = 1;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int width = getMeasuredWidth();
        int height = getMeasuredHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        if (mLastHeight != height) {
            mLastHeight = height;
            mPaintGraph.setShader(new LinearGradient(
                    0, 0, 0, height,
                    Color.argb(145, Color.red(mGraphColor), Color.green(mGraphColor), Color.blue(mGraphColor)),
                    Color.argb(12, Color.red(mGraphColor), Color.green(mGraphColor), Color.blue(mGraphColor)),
                    Shader.TileMode.CLAMP));
        }
        boolean isRTL = Utils.isRTL(this);

        for (int i = 1; i < 6; i++) {
            float y = ((float) height / 6) * i;
            canvas.drawLine(0, y, width, y, mPaintLine);
        }

        for (int i = 0; i < 7; i++) {
            float x = ((float) width / 6) * i;
            float offset = (float) width / 6 / 4 * state;
            if (isRTL) {
                x += offset;
            } else {
                x -= offset;
            }
            canvas.drawLine(x, 0, x, height, mPaintLine);
        }

        mPathGraph.reset();
        mPathStroke.reset();
        if (!mPercentages.isEmpty()) {
            float graphX;
            if (isRTL) {
                graphX = ((float) width / 24) * (mPercentages.size() - 1);
            } else {
                graphX = width - ((float) width / 24) * (mPercentages.size() - 1);
            }
            mPathGraph.moveTo(graphX, height);
            float x = graphX;
            float y;
            for (int i = 0; i < mPercentages.size(); i++) {
                if (isRTL) {
                    x = graphX - ((float) width / 24) * i;
                } else {
                    x = graphX + ((float) width / 24) * i;
                }
                y = ((float) (100 - mPercentages.get(i)) / 100) * height;
                mPathGraph.lineTo(x, y);
                if (i == 0) {
                    mPathStroke.moveTo(x, y);
                } else {
                    mPathStroke.lineTo(x, y);
                }
            }
            mPathGraph.lineTo(x, height);
            mPathGraph.close();

            canvas.drawPath(mPathGraph, mPaintGraph);
            canvas.drawPath(mPathStroke, mPaintGraphStroke);
        }

        if (mEdgeVisible) {
            canvas.drawRect(0, 0, width, height, mPaintEdge);
        }
    }

    @Override
    protected void onRestoreInstanceState(Parcelable state) {
        if (state instanceof Bundle) {
            Bundle bundle = (Bundle) state;
            ArrayList<Integer> saved = bundle.getIntegerArrayList("arrayList");
            if (saved != null) {
                mPercentages = saved;
            }
            super.onRestoreInstanceState(bundle.getParcelable("superState"));
            return;
        }
        super.onRestoreInstanceState(state);
    }

    @Override
    protected Parcelable onSaveInstanceState() {
        Bundle bundle = new Bundle();
        bundle.putParcelable("superState", super.onSaveInstanceState());
        bundle.putIntegerArrayList("arrayList", mPercentages);
        return bundle;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);

        float desiredWidth = getResources().getDimension(R.dimen.xygraph_width);
        float desiredHeight = getResources().getDimension(R.dimen.xygraph_height);

        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int heightSize = MeasureSpec.getSize(heightMeasureSpec);

        float width;
        float height;

        if (widthMode == MeasureSpec.EXACTLY) width = widthSize;
        else if (widthMode == MeasureSpec.AT_MOST) width = Math.min(desiredWidth, widthSize);
        else width = desiredWidth;

        if (heightMode == MeasureSpec.EXACTLY) height = heightSize;
        else if (heightMode == MeasureSpec.AT_MOST) height = Math.min(desiredHeight, heightSize);
        else height = desiredHeight;

        setMeasuredDimension((int) width, (int) height);
    }

}
