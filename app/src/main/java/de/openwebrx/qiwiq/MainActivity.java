package de.openwebrx.qiwiq;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.inputmethod.InputMethodManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;

public class MainActivity extends Activity {
    private static final String PREFERENCES = "receivers";
    private static final String RECEIVER_LIST = "recent";
    private static final int LOCATION_PERMISSION_REQUEST = 1001;
    private static final String RECEIVERBOOK_URL = "https://www.receiverbook.de/?type=openwebrx";
    private static final String RECEIVERBOOK_MAP_URL = "https://www.receiverbook.de/map?type=openwebrx";
    private static final String NOMINATIM_USER_AGENT =
            "OpenWebRXMobile/1.6 (+https://github.com/jketterl/OpenWebRX)";
    private static final long MAX_LOCATION_AGE_MS = 10 * 60 * 1000;
    private static final long COUNTRY_LOOKUP_INTERVAL_MS = 1000;
    private static final int BACKGROUND = Color.rgb(15, 19, 21);
    private static final int PANEL = Color.rgb(23, 29, 32);
    private static final int BUTTON = Color.rgb(31, 39, 42);
    private static final int ACCENT = Color.rgb(113, 183, 166);
    private static final int MUTED = Color.rgb(160, 170, 172);
    private static final int BORDER = Color.rgb(48, 59, 62);

    private EditText addressInput;
    private LinearLayout recentList;
    private WebView webView;
    private boolean returnToReceiverbook;
    private boolean receiverbookScreen;
    private boolean receiverbookMapMode;
    private boolean hasReceiverbookMapCenter;
    private double receiverbookMapLatitude;
    private double receiverbookMapLongitude;
    private int receiverbookMapZoom;
    private final double[] receiverbookCountryBounds = new double[4];
    private final Map<String, double[]> countryBoundsCache = new HashMap<>();
    private boolean hasReceiverbookCountryBounds;
    private long nextCountryLookupAt;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private LocationManager locationManager;
    private LocationListener locationListener;
    private Runnable locationTimeout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(Color.BLACK);
        showHome(null);
    }

    private void showHome(String address) {
        cancelLocationRequest();
        releaseWebView();
        returnToReceiverbook = false;
        receiverbookScreen = false;
        receiverbookMapMode = false;

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);
        LinearLayout content = column();
        content.setPadding(dp(22), dp(20), dp(22), dp(28));
        scroll.addView(content);

        LinearLayout header = row();
        LinearLayout identity = column();
        TextView title = label("OpenWebRX Remote", 20, Color.WHITE);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        identity.addView(title);
        TextView subtitle = label("Receiver access", 12, MUTED);
        subtitle.setPadding(0, dp(2), 0, 0);
        identity.addView(subtitle);
        header.addView(identity, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView plus = label("OpenWebRX+", 12, MUTED);
        plus.setPadding(dp(10), dp(7), dp(10), dp(7));
        plus.setBackground(buttonBackground(PANEL, dp(6), BORDER));
        header.addView(plus);
        content.addView(header);

        TextView headline = label("Listen to a receiver", 27, Color.WHITE);
        headline.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        headline.setPadding(0, dp(42), 0, 0);
        content.addView(headline);
        TextView caption = label("Connect directly, or find a public receiver in Receiverbook.",
                15, MUTED);
        caption.setPadding(0, dp(8), 0, dp(24));
        content.addView(caption);

        LinearLayout card = column();
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.setBackground(buttonBackground(PANEL, dp(8), BORDER));
        TextView addressLabel = label("Receiver URL", 14, Color.WHITE);
        card.addView(addressLabel);
        addressInput = new EditText(this);
        addressInput.setSingleLine(true);
        addressInput.setTextColor(Color.WHITE);
        addressInput.setHintTextColor(MUTED);
        addressInput.setHint("http://receiver.example:8073");
        addressInput.setTextSize(15);
        addressInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        addressInput.setPadding(dp(12), 0, dp(12), 0);
        addressInput.setBackground(buttonBackground(BACKGROUND, dp(6), BORDER));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(50));
        inputParams.topMargin = dp(10);
        card.addView(addressInput, inputParams);
        Button connect = actionButton("Connect", true);
        LinearLayout.LayoutParams connectParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
        connectParams.topMargin = dp(12);
        card.addView(connect, connectParams);
        connect.setOnClickListener(view -> connect(addressInput.getText().toString()));
        content.addView(card);

        TextView recentTitle = label("Recent receivers", 17, Color.WHITE);
        recentTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        recentTitle.setPadding(0, dp(28), 0, dp(10));
        content.addView(recentTitle);
        recentList = column();
        content.addView(recentList);
        refreshRecentReceivers();

        Button browse = actionButton("Browse Receiverbook", false);
        LinearLayout.LayoutParams browseParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
        browseParams.topMargin = dp(8);
        content.addView(browse, browseParams);
        browse.setOnClickListener(view -> showReceiverbook());

        setContentView(scroll);
        applySystemBarInsets(scroll);
        if (address != null) {
            addressInput.setText(address);
        }
    }

    private void connect(String input) {
        final String address;
        try {
            address = ReceiverAddress.normalize(input);
        } catch (IllegalArgumentException | URISyntaxException exception) {
            Toast.makeText(this, exception.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(addressInput.getWindowToken(), 0);
        saveRecentReceiver(address);
        showReceiver(address);
    }

    private void showReceiver(String address) {
        releaseWebView();
        receiverbookScreen = false;
        LinearLayout screen = column();
        screen.setBackgroundColor(Color.BLACK);
        LinearLayout toolbar = row();
        toolbar.setPadding(dp(8), dp(5), dp(8), dp(5));

        Button back = actionButton("‹", false);
        toolbar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(44)));
        back.setOnClickListener(view -> {
            if (returnToReceiverbook) {
                showReceiverbook(receiverbookMapMode);
            } else {
                showHome(address);
            }
        });

        String host = Uri.parse(address).getHost();
        TextView receiverName = label(host == null ? address : host, 14, Color.WHITE);
        receiverName.setGravity(Gravity.CENTER);
        receiverName.setSingleLine(true);
        receiverName.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        toolbar.addView(receiverName, new LinearLayout.LayoutParams(0, dp(44), 1));

        Button reload = actionButton("↻", false);
        toolbar.addView(reload, new LinearLayout.LayoutParams(dp(48), dp(44)));
        reload.setOnClickListener(view -> webView.reload());
        screen.addView(toolbar);

        webView = createWebView(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String scheme = request.getUrl().getScheme();
                return !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme));
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                       android.webkit.WebResourceError error) {
                if (request.isForMainFrame()) {
                    Toast.makeText(MainActivity.this, "Could not load receiver. Check its address and connection.",
                            Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M
                        && failingUrl != null && failingUrl.equals(view.getUrl())) {
                    Toast.makeText(MainActivity.this, "Could not load receiver. Check its address and connection.",
                            Toast.LENGTH_LONG).show();
                }
            }
        });
        screen.addView(webView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(screen);
        applySystemBarInsets(screen);
        webView.loadUrl(address);
    }

    private void showReceiverbook() {
        showReceiverbook(false);
    }

    private void showReceiverbook(boolean mapMode) {
        releaseWebView();
        receiverbookScreen = true;
        receiverbookMapMode = mapMode;

        LinearLayout screen = column();
        screen.setBackgroundColor(Color.BLACK);
        LinearLayout toolbar = row();
        toolbar.setPadding(dp(8), dp(5), dp(8), dp(5));

        Button back = actionButton("‹", false);
        toolbar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(44)));
        back.setOnClickListener(view -> showHome(null));

        TextView title = label("RECEIVERBOOK · OPENWEBRX", 14, Color.WHITE);
        title.setGravity(Gravity.CENTER);
        toolbar.addView(title, new LinearLayout.LayoutParams(0, dp(44), 1));

        Button mode = actionButton(mapMode ? "LIST" : "MAP", true);
        toolbar.addView(mode, new LinearLayout.LayoutParams(dp(64), dp(44)));
        mode.setOnClickListener(view -> {
            if (mapMode) {
                showReceiverbook(false);
            } else {
                chooseMapArea();
            }
        });

        Button reload = actionButton("↻", false);
        toolbar.addView(reload, new LinearLayout.LayoutParams(dp(48), dp(44)));
        reload.setOnClickListener(view -> webView.reload());
        screen.addView(toolbar);

        webView = createWebView(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
                if (!("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
                    return true;
                }
                if (isReceiverbookHost(uri.getHost())) {
                    String path = uri.getPath();
                    if (path == null) {
                        path = "";
                    }
                    if ("/map".equals(path)
                            && !"openwebrx".equals(uri.getQueryParameter("type"))) {
                        view.loadUrl(RECEIVERBOOK_MAP_URL);
                        return true;
                    }
                    if (("/".equals(path) || path.isEmpty())
                            && !"openwebrx".equals(uri.getQueryParameter("type"))) {
                        view.loadUrl(RECEIVERBOOK_URL);
                        return true;
                    }
                    return false;
                }

                connectDirectoryReceiver(uri.toString());
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                String host = Uri.parse(url).getHost();
                if (isReceiverbookHost(host)) {
                    view.evaluateJavascript(
                            "(function() {" +
                                    "document.querySelectorAll('a[target=\"_blank\"]').forEach(function(link) {" +
                                    "link.removeAttribute('target');" +
                                    "});" +
                                    "document.addEventListener('click', function(event) {" +
                                    "var link = event.target.closest('a[target=\"_blank\"]');" +
                                    "if (link) { event.preventDefault(); window.location.href = link.href; }" +
                                    "}, true);" +
                                    "})();",
                            null);
                    if (receiverbookMapMode && "/map".equals(Uri.parse(url).getPath())
                            && (hasReceiverbookMapCenter || hasReceiverbookCountryBounds)) {
                        centerReceiverbookMap(view);
                    }
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                       android.webkit.WebResourceError error) {
                if (request.isForMainFrame()) {
                    Toast.makeText(MainActivity.this, "Could not load Receiverbook. Check your connection.",
                            Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M
                        && failingUrl != null && failingUrl.equals(view.getUrl())) {
                    Toast.makeText(MainActivity.this, "Could not load Receiverbook. Check your connection.",
                            Toast.LENGTH_LONG).show();
                }
            }
        });
        screen.addView(webView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        if (mapMode && hasReceiverbookCountryBounds) {
            TextView attribution = label(
                    "Country bounds © OpenStreetMap contributors · Google Maps", 10, Color.GRAY);
            attribution.setGravity(Gravity.CENTER);
            screen.addView(attribution, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(20)));
        }
        setContentView(screen);
        applySystemBarInsets(screen);
        webView.loadUrl(mapMode ? RECEIVERBOOK_MAP_URL : RECEIVERBOOK_URL);
    }

    private void chooseMapArea() {
        String[] choices = {"Use current location", "Choose a country"};
        new AlertDialog.Builder(this)
                .setTitle("Center map on")
                .setItems(choices, (dialog, which) -> {
                    if (which == 0) {
                        requestCurrentLocation();
                    } else {
                        chooseCountry();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void requestCurrentLocation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION},
                    LOCATION_PERMISSION_REQUEST);
            return;
        }

        LocationManager manager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (manager == null) {
            showLocationError("Location service is unavailable.");
            return;
        }

        try {
            if (!manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                showLocationError("Enable device location and try again.");
                return;
            }

            Location lastKnown = manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            if (lastKnown != null && System.currentTimeMillis() - lastKnown.getTime() <= MAX_LOCATION_AGE_MS) {
                centerMapOn(lastKnown.getLatitude(), lastKnown.getLongitude(), 9);
                return;
            }

            locationManager = manager;
            locationListener = location -> {
                cancelLocationRequest();
                centerMapOn(location.getLatitude(), location.getLongitude(), 9);
            };
            locationTimeout = () -> {
                cancelLocationRequest();
                showLocationError("Could not get your location. Try choosing a country instead.");
            };
            manager.requestSingleUpdate(LocationManager.NETWORK_PROVIDER, locationListener,
                    mainHandler.getLooper());
            mainHandler.postDelayed(locationTimeout, 20000);
        } catch (SecurityException | IllegalArgumentException exception) {
            cancelLocationRequest();
            showLocationError("Could not access device location.");
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                requestCurrentLocation();
            } else {
                showLocationError("Location permission was denied.");
            }
        }
    }

    private void chooseCountry() {
        List<String> countries = new ArrayList<>();
        for (String countryCode : Locale.getISOCountries()) {
            countries.add(new Locale("", countryCode).getDisplayCountry(Locale.getDefault()));
        }
        Collections.sort(countries, String.CASE_INSENSITIVE_ORDER);

        String[] countryNames = countries.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("Choose a country")
                .setItems(countryNames, (dialog, which) -> centerMapOnCountry(countryNames[which]))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void centerMapOnCountry(String country) {
        double[] cachedBounds = countryBoundsCache.get(country);
        if (cachedBounds != null) {
            showCountryBounds(cachedBounds);
            return;
        }

        long lookupAt = reserveCountryLookupTime();
        new Thread(() -> {
            try {
                long wait = lookupAt - System.currentTimeMillis();
                if (wait > 0) {
                    Thread.sleep(wait);
                }
                double[] bounds = fetchCountryBounds(country);
                runOnUiThread(() -> {
                    if (isFinishing() || !receiverbookScreen) {
                        return;
                    }
                    countryBoundsCache.put(country, bounds);
                    showCountryBounds(bounds);
                });
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            } catch (IOException | JSONException | IllegalArgumentException exception) {
                runOnUiThread(() -> showLocationError("Could not find that country's borders."));
            }
        }, "receiverbook-country-lookup").start();
    }

    private void showCountryBounds(double[] bounds) {
        System.arraycopy(bounds, 0, receiverbookCountryBounds, 0, bounds.length);
        hasReceiverbookCountryBounds = true;
        hasReceiverbookMapCenter = false;
        showReceiverbook(true);
    }

    private synchronized long reserveCountryLookupTime() {
        long now = System.currentTimeMillis();
        long lookupAt = Math.max(now, nextCountryLookupAt);
        nextCountryLookupAt = lookupAt + COUNTRY_LOOKUP_INTERVAL_MS;
        return lookupAt;
    }

    private double[] fetchCountryBounds(String country)
            throws IOException, JSONException {
        String query = URLEncoder.encode(country, StandardCharsets.UTF_8.name());
        URL url = new URL("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1"
                + "&featuretype=country&q=" + query);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(10000);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Accept-Language", Locale.getDefault().toLanguageTag());
        connection.setRequestProperty("User-Agent", NOMINATIM_USER_AGENT);

        try {
            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new IOException("Country lookup returned HTTP " + responseCode);
            }

            StringBuilder response = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
            }

            JSONArray results = new JSONArray(response.toString());
            if (results.length() == 0) {
                throw new IOException("Country was not found");
            }

            JSONArray bounds = results.getJSONObject(0).getJSONArray("boundingbox");
            String[] coordinates = new String[bounds.length()];
            for (int i = 0; i < bounds.length(); i++) {
                coordinates[i] = bounds.getString(i);
            }
            return CountryBounds.parse(coordinates);
        } finally {
            connection.disconnect();
        }
    }

    private void centerMapOn(double latitude, double longitude, int zoom) {
        if (Double.isNaN(latitude) || Double.isInfinite(latitude) || Math.abs(latitude) > 90
                || Double.isNaN(longitude) || Double.isInfinite(longitude) || Math.abs(longitude) > 180) {
            showLocationError("The selected map location is invalid.");
            return;
        }

        hasReceiverbookMapCenter = true;
        receiverbookMapLatitude = latitude;
        receiverbookMapLongitude = longitude;
        receiverbookMapZoom = zoom;
        hasReceiverbookCountryBounds = false;
        showReceiverbook(true);
    }

    private void centerReceiverbookMap(WebView view) {
        if (hasReceiverbookCountryBounds) {
            centerReceiverbookCountry(view);
            return;
        }

        String script = "(function retry(attempt) {" +
                "var map = $('.map-container').data('map');" +
                "if (map) {" +
                "var center = {lat:" + receiverbookMapLatitude + ",lng:" + receiverbookMapLongitude + "};" +
                "setTimeout(function() {" +
                "google.maps.event.trigger(map, 'resize');" +
                "map.setCenter(center);" +
                "map.setZoom(" + receiverbookMapZoom + ");" +
                "}, 1200);" +
                "return;" +
                "}" +
                "if (attempt < 20) setTimeout(function() { retry(attempt + 1); }, 250);" +
                "})(0);";
        view.evaluateJavascript(script, null);
    }

    private void centerReceiverbookCountry(WebView view) {
        String script = "(function retry(attempt) {" +
                "var map = $('.map-container').data('map');" +
                "if (map) {" +
                "var fitCountry = function() {" +
                "var bounds = new google.maps.LatLngBounds(" +
                "new google.maps.LatLng(" + receiverbookCountryBounds[0] + "," + receiverbookCountryBounds[2] + ")," +
                "new google.maps.LatLng(" + receiverbookCountryBounds[1] + "," + receiverbookCountryBounds[3] + "));" +
                "google.maps.event.trigger(map, 'resize');" +
                "map.fitBounds(bounds, 32);" +
                "};" +
                "setTimeout(fitCountry, 800);" +
                "setTimeout(fitCountry, 1800);" +
                "return;" +
                "}" +
                "if (attempt < 20) setTimeout(function() { retry(attempt + 1); }, 250);" +
                "})(0);";
        view.evaluateJavascript(script, null);
    }

    private void cancelLocationRequest() {
        if (locationManager != null && locationListener != null) {
            locationManager.removeUpdates(locationListener);
        }
        if (locationTimeout != null) {
            mainHandler.removeCallbacks(locationTimeout);
        }
        locationManager = null;
        locationListener = null;
        locationTimeout = null;
    }

    private void showLocationError(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private WebView createWebView(WebViewClient client) {
        WebView view = new WebView(this);
        view.setBackgroundColor(Color.BLACK);
        view.getSettings().setJavaScriptEnabled(true);
        view.getSettings().setDomStorageEnabled(true);
        view.getSettings().setMediaPlaybackRequiresUserGesture(false);
        view.getSettings().setUseWideViewPort(true);
        view.getSettings().setLoadWithOverviewMode(true);
        view.getSettings().setSupportZoom(false);
        view.getSettings().setBuiltInZoomControls(false);
        view.getSettings().setDisplayZoomControls(false);
        view.getSettings().setSupportMultipleWindows(false);
        view.setWebViewClient(client);
        return view;
    }

    private void connectDirectoryReceiver(String url) {
        try {
            String address = ReceiverAddress.normalize(url);
            returnToReceiverbook = true;
            saveRecentReceiver(address);
            showReceiver(address);
        } catch (IllegalArgumentException | URISyntaxException exception) {
            Toast.makeText(this, exception.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private boolean isReceiverbookHost(String host) {
        return "receiverbook.de".equalsIgnoreCase(host) || "www.receiverbook.de".equalsIgnoreCase(host);
    }

    private void releaseWebView() {
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
    }

    private void applySystemBarInsets(View view) {
        if (Build.VERSION.SDK_INT < 35) {
            return;
        }

        int left = view.getPaddingLeft();
        int top = view.getPaddingTop();
        int right = view.getPaddingRight();
        int bottom = view.getPaddingBottom();
        view.setOnApplyWindowInsetsListener((target, insets) -> {
            Insets systemBars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            target.setPadding(left + systemBars.left, top + systemBars.top,
                    right + systemBars.right, bottom + systemBars.bottom);
            return insets;
        });
        view.requestApplyInsets();
    }

    private void saveRecentReceiver(String address) {
        Set<String> receivers = new LinkedHashSet<>();
        receivers.add(address);
        receivers.addAll(loadRecentReceivers());
        List<String> mostRecent = new ArrayList<>(receivers);
        if (mostRecent.size() > 5) {
            mostRecent = mostRecent.subList(0, 5);
        }
        getSharedPreferences(PREFERENCES, MODE_PRIVATE).edit()
                .putString(RECEIVER_LIST, android.text.TextUtils.join("\n", mostRecent))
                .apply();
    }

    private List<String> loadRecentReceivers() {
        String stored = getSharedPreferences(PREFERENCES, MODE_PRIVATE).getString(RECEIVER_LIST, "");
        List<String> receivers = new ArrayList<>();
        for (String receiver : stored.split("\n")) {
            if (!receiver.isEmpty()) {
                receivers.add(receiver);
            }
        }
        return receivers;
    }

    private void refreshRecentReceivers() {
        recentList.removeAllViews();
        List<String> receivers = loadRecentReceivers();
        if (receivers.isEmpty()) {
            TextView empty = label("No recent receivers yet.", 14, MUTED);
            empty.setPadding(0, dp(8), 0, dp(8));
            recentList.addView(empty);
            return;
        }

        for (String receiver : receivers) {
            Button item = actionButton(receiver, false);
            item.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
            item.setTextSize(14);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(48));
            params.bottomMargin = dp(8);
            recentList.addView(item, params);
            item.setOnClickListener(view -> connect(receiver));
        }
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private TextView label(String value, int size, int color) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        return text;
    }

    private Button actionButton(String text, boolean selected) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(14);
        button.setTextColor(selected ? Color.rgb(18, 30, 29) : Color.WHITE);
        button.setAllCaps(false);
        button.setBackground(buttonBackground(selected ? ACCENT : BUTTON, dp(6),
                selected ? ACCENT : BORDER));
        return button;
    }

    private GradientDrawable buttonBackground(int color, int radius) {
        return buttonBackground(color, radius, Color.DKGRAY);
    }

    private GradientDrawable buttonBackground(int color, int radius, int stroke) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(radius);
        background.setStroke(dp(1), stroke);
        return background;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onBackPressed() {
        if (webView != null) {
            if (webView.canGoBack()) {
                webView.goBack();
            } else if (receiverbookScreen) {
                showHome(null);
            } else if (returnToReceiverbook) {
                showReceiverbook(receiverbookMapMode);
            } else {
                showHome(null);
            }
        } else {
            super.onBackPressed();
        }
    }
}
