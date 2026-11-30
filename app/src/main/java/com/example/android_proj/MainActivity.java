package com.example.android_proj;

import android.graphics.Color;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.BarLineChartBase;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.github.mikephil.charting.highlight.Highlight;
import com.github.mikephil.charting.listener.OnChartValueSelectedListener;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Лінійна і стовпчаста діаграми за допомогою сторонньої бібліотеки MPAndroidChart.
 * Лінійна — курс біткоїна з 2013 року, стовпчаста — курс долара до гривні з 1996 року.
 */
public class MainActivity extends AppCompatActivity {

    // курс BTC, USD — ціна закриття на кінець року (CoinMarketCap)
    private static final int BTC_FROM = 2013;
    private static final float[] BTC = {
            754, 320, 430, 964, 14156, 3742, 7194, 29002, 46306, 16547, 42265, 93429, 87500,
    };

    // офіційний курс НБУ, гривень за 1 USD — на кінець року (з 1996 року, коли ввели гривню)
    private static final int USD_FROM = 1996;
    private static final float[] USD = {
            1.89f, 1.90f, 3.43f, 5.22f, 5.43f, 5.30f, 5.33f, 5.33f, 5.31f, 5.05f,
            5.05f, 5.05f, 7.70f, 7.99f, 7.96f, 7.99f, 7.99f, 7.99f, 15.77f, 24.00f,
            27.19f, 28.07f, 27.69f, 23.69f, 28.27f, 27.28f, 36.57f, 37.98f, 42.04f, 42.39f,
    };

    private int primary, foreground, muted, border;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        primary = ContextCompat.getColor(this, R.color.cennge_primary);
        foreground = ContextCompat.getColor(this, R.color.cennge_foreground);
        muted = ContextCompat.getColor(this, R.color.cennge_muted);
        border = ContextCompat.getColor(this, R.color.cennge_border);

        setupBitcoinChart();
        setupDollarChart();
    }

    /** Лінійна діаграма: курс біткоїна. */
    private void setupBitcoinChart() {
        List<Entry> entries = new ArrayList<>();
        for (int i = 0; i < BTC.length; i++) {
            entries.add(new Entry(BTC_FROM + i, BTC[i]));
        }

        LineDataSet set = new LineDataSet(entries, "BTC, $");
        set.setColor(primary);
        set.setLineWidth(2.5f);
        set.setCircleColor(primary);
        set.setCircleRadius(3.5f);
        set.setCircleHoleColor(ContextCompat.getColor(this, R.color.cennge_surface_3));
        set.setDrawValues(false);
        set.setAxisDependency(YAxis.AxisDependency.RIGHT); // значення за правою шкалою
        set.setMode(LineDataSet.Mode.HORIZONTAL_BEZIER); // плавна лінія
        set.setDrawFilled(true);                          // заливка під лінією
        set.setFillDrawable(ContextCompat.getDrawable(this, R.drawable.chart_fill));
        set.setHighLightColor(foreground);
        set.setDrawHorizontalHighlightIndicator(false);

        LineChart chart = findViewById(R.id.btcChart);
        chart.setData(new LineData(set));
        style(chart, money());

        TextView value = findViewById(R.id.btcValue);
        showValue(value, BTC_FROM + BTC.length - 1, BTC[BTC.length - 1], true);
        chart.setOnChartValueSelectedListener(listener(value, true));

        chart.animateX(1200);
    }

    /** Стовпчаста діаграма: курс долара в гривнях. */
    private void setupDollarChart() {
        List<BarEntry> entries = new ArrayList<>();
        for (int i = 0; i < USD.length; i++) {
            entries.add(new BarEntry(USD_FROM + i, USD[i]));
        }

        BarDataSet set = new BarDataSet(entries, "UAH за 1 USD");
        set.setColor(primary);
        set.setHighLightColor(foreground);
        set.setHighLightAlpha(255);
        set.setDrawValues(false);
        set.setAxisDependency(YAxis.AxisDependency.RIGHT); // значення за правою шкалою

        BarData data = new BarData(set);
        data.setBarWidth(0.7f);

        BarChart chart = findViewById(R.id.usdChart);
        chart.setData(data);
        chart.setFitBars(true);
        style(chart, new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                return String.format(Locale.US, "%.0f ₴", value);
            }
        });

        TextView value = findViewById(R.id.usdValue);
        showValue(value, USD_FROM + USD.length - 1, USD[USD.length - 1], false);
        chart.setOnChartValueSelectedListener(listener(value, false));

        chart.animateY(1200);
    }

    /** Спільне оформлення обох діаграм під темну тему. */
    private void style(BarLineChartBase<?> chart, ValueFormatter yFormatter) {
        chart.getDescription().setEnabled(false);
        chart.getLegend().setEnabled(false);
        chart.setNoDataTextColor(muted);
        chart.setScaleYEnabled(false);       // масштабувати лише по осі X
        chart.setDoubleTapToZoomEnabled(false);
        chart.setExtraBottomOffset(6f);

        XAxis x = chart.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setTextColor(muted);
        x.setTextSize(11f);
        x.setDrawGridLines(false);
        x.setAxisLineColor(border);
        x.setGranularity(1f);
        x.setLabelCount(6);
        x.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                return String.valueOf(Math.round(value)); // рік
            }
        });

        YAxis left = chart.getAxisLeft();
        left.setEnabled(false);

        YAxis right = chart.getAxisRight(); // шкала праворуч, як на біржових графіках
        right.setTextColor(muted);
        right.setTextSize(11f);
        right.setGridColor(border);
        right.setDrawAxisLine(false);
        right.setAxisMinimum(0f);
        right.setValueFormatter(yFormatter);
    }

    /** Формат долара: $90k. */
    private static ValueFormatter money() {
        return new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                return value >= 1000 ? String.format(Locale.US, "$%.0fk", value / 1000)
                        : String.format(Locale.US, "$%.0f", value);
            }
        };
    }

    /** Натискання на точку / стовпчик показує рік і значення над діаграмою. */
    private OnChartValueSelectedListener listener(TextView target, boolean bitcoin) {
        return new OnChartValueSelectedListener() {
            @Override
            public void onValueSelected(Entry e, Highlight h) {
                showValue(target, Math.round(e.getX()), e.getY(), bitcoin);
            }

            @Override
            public void onNothingSelected() {
            }
        };
    }

    private static void showValue(TextView target, int year, float value, boolean bitcoin) {
        String text = bitcoin
                ? String.format(Locale.US, "%d · $%,.0f", year, value).replace(',', ' ')
                : String.format(Locale.US, "%d · %.2f ₴", year, value);
        target.setText(text);
        target.setTextColor(Color.WHITE);
    }
}
