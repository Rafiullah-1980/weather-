package com.rafiullah.weather;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    static final String URL =
        "https://www.accuweather.com/en/pk/islamabad/258278/weather-forecast/258278";

    static final String JS =
        "(function(){" +
        "function t(root,s){var e=root.querySelector(s);return e?e.innerText.replace(/\\s+/g,' ').trim():'';}" +
        "var r={};" +
        "var c=document.querySelector('.cur-con-weather-card')||document;" +
        "r.temp=t(c,'.temp-container .temp')||t(c,'.temp');" +
        "r.phrase=t(c,'.phrase');" +
        "r.realfeel=t(c,'.real-feel');" +
        "r.details=[];" +
        "document.querySelectorAll('.spaced-content.detail').forEach(function(d){r.details.push(d.innerText.replace(/\\s+/g,' ').trim());});" +
        "r.days=[];" +
        "document.querySelectorAll('.daily-list-item, a.daily-list-item').forEach(function(d){" +
        " r.days.push({date:t(d,'.date')||t(d,'.module-header.dow'),hi:t(d,'.temp-hi')||t(d,'.high'),lo:t(d,'.temp-lo')||t(d,'.low'),phrase:t(d,'.phrase')||t(d,'.daily-forecast-card-phrase')});});" +
        "r.title=document.title;" +
        "r.text=(document.body?document.body.innerText:'').replace(/\\s+/g,' ').substring(0,1200);" +
        "return JSON.stringify(r);})()";

    WebView web;
    TextView tvTemp, tvPhrase, tvDetails, tvStatus;
    LinearLayout daysBox;
    Button btn;
    Handler h = new Handler(Looper.getMainLooper());
    int attempts = 0;
    SharedPreferences prefs;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    TextView tv(int size, boolean bold, int color) {
        TextView t = new TextView(this);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("w", MODE_PRIVATE);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0B3D91"));

        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(40), dp(20), dp(20));
        sv.addView(col);

        TextView city = tv(22, true, Color.WHITE);
        city.setText("Islamabad, Pakistan");
        city.setGravity(Gravity.CENTER);
        col.addView(city);

        tvTemp = tv(64, true, Color.WHITE);
        tvTemp.setGravity(Gravity.CENTER);
        tvTemp.setText("--");
        col.addView(tvTemp);

        tvPhrase = tv(20, false, Color.WHITE);
        tvPhrase.setGravity(Gravity.CENTER);
        col.addView(tvPhrase);

        tvDetails = tv(14, false, Color.parseColor("#DDE8FF"));
        tvDetails.setPadding(0, dp(12), 0, dp(12));
        tvDetails.setGravity(Gravity.CENTER);
        col.addView(tvDetails);

        TextView hdr = tv(18, true, Color.WHITE);
        hdr.setText("Forecast");
        hdr.setPadding(0, dp(10), 0, dp(6));
        col.addView(hdr);

        daysBox = new LinearLayout(this);
        daysBox.setOrientation(LinearLayout.VERTICAL);
        col.addView(daysBox);

        btn = new Button(this);
        btn.setText("Refresh");
        btn.setOnClickListener(v -> load());
        col.addView(btn);

        tvStatus = tv(12, false, Color.parseColor("#BBD0FF"));
        tvStatus.setGravity(Gravity.CENTER);
        tvStatus.setPadding(0, dp(8), 0, 0);
        col.addView(tvStatus);

        root.addView(sv, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Hidden WebView that loads AccuWeather like a normal browser
        web = new WebView(this);
        web.setAlpha(0.01f);
        root.addView(web, new FrameLayout.LayoutParams(dp(2), dp(2)));
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String url) {
                attempts = 0;
                h.postDelayed(MainActivity.this::extract, 3000);
            }
        });

        setContentView(root);

        String cached = prefs.getString("json", null);
        if (cached != null) {
            render(cached, "Last saved: " + prefs.getString("time", ""));
        }
        load();
    }

    void load() {
        tvStatus.setText("Updating from AccuWeather…");
        web.loadUrl(URL);
    }

    void extract() {
        web.evaluateJavascript(JS, value -> {
            try {
                Object o = new JSONTokener(value).nextValue();
                String json = (o instanceof String) ? (String) o : "";
                JSONObject j = new JSONObject(json);
                if (j.optString("temp").isEmpty() && attempts < 4) {
                    attempts++;
                    h.postDelayed(this::extract, 3000);
                    return;
                }
                String now = new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(new Date());
                if (!j.optString("temp").isEmpty()) {
                    prefs.edit().putString("json", json).putString("time", now).apply();
                    render(json, "Updated: " + now);
                } else {
                    render(json, "Could not read temperature (page layout/blocked). Showing page text.");
                }
            } catch (Exception e) {
                tvStatus.setText("Error: " + e.getMessage());
            }
        });
    }

    void render(String json, String status) {
        try {
            JSONObject j = new JSONObject(json);
            String temp = j.optString("temp");
            tvTemp.setText(temp.isEmpty() ? "--" : temp);
            tvPhrase.setText(j.optString("phrase"));
            StringBuilder d = new StringBuilder();
            String rf = j.optString("realfeel");
            if (!rf.isEmpty()) d.append(rf).append("\n");
            JSONArray det = j.optJSONArray("details");
            if (det != null) for (int i = 0; i < det.length(); i++) d.append(det.getString(i)).append("\n");
            if (temp.isEmpty()) d.append(j.optString("text"));
            tvDetails.setText(d.toString().trim());

            daysBox.removeAllViews();
            JSONArray days = j.optJSONArray("days");
            if (days != null) {
                for (int i = 0; i < days.length(); i++) {
                    JSONObject x = days.getJSONObject(i);
                    TextView row = tv(15, false, Color.WHITE);
                    row.setPadding(dp(12), dp(10), dp(12), dp(10));
                    row.setBackgroundColor(Color.parseColor("#1E56B8"));
                    row.setText(x.optString("date") + "   " + x.optString("hi") + " / " +
                        x.optString("lo") + "\n" + x.optString("phrase"));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.bottomMargin = dp(6);
                    daysBox.addView(row, lp);
                }
            }
            tvStatus.setText(status + "\nSource: accuweather.com");
        } catch (Exception e) {
            tvStatus.setText("Error: " + e.getMessage());
        }
    }
}
