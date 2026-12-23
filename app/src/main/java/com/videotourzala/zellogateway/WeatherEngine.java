package com.videotourzala.zellogateway;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Open-Meteo based weather retrieval. Network work is always performed off the UI thread. */
public final class WeatherEngine {
    public interface Callback {
        void onSuccess(String speechText, String details);
        void onError(String message);
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public void fetch(double latitude, double longitude, String language, Callback callback) {
        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                String endpoint = String.format(Locale.US,
                        "https://api.open-meteo.com/v1/forecast?latitude=%.5f&longitude=%.5f"
                        + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m"
                        + "&hourly=temperature_2m,precipitation_probability,weather_code"
                        + "&forecast_days=2&timezone=auto", latitude, longitude);
                connection = (HttpURLConnection) new URL(endpoint).openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(12000);
                connection.setRequestProperty("Accept", "application/json");
                int status = connection.getResponseCode();
                if (status < 200 || status >= 300) throw new Exception("HTTP " + status);
                StringBuilder body = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), "UTF-8"))) {
                    String line;
                    while ((line = reader.readLine()) != null) body.append(line);
                }
                JSONObject root = new JSONObject(body.toString());
                JSONObject current = root.getJSONObject("current");
                double temp = current.optDouble("temperature_2m", Double.NaN);
                double feels = current.optDouble("apparent_temperature", Double.NaN);
                int humidity = current.optInt("relative_humidity_2m", -1);
                double wind = current.optDouble("wind_speed_10m", Double.NaN);
                double rain = current.optDouble("precipitation", Double.NaN);
                int code = current.optInt("weather_code", -1);
                String condition = condition(code, language);
                JSONObject hourly = root.optJSONObject("hourly");
                String nextHours = "";
                if (hourly != null) {
                    JSONArray times = hourly.optJSONArray("time");
                    JSONArray temps = hourly.optJSONArray("temperature_2m");
                    JSONArray probs = hourly.optJSONArray("precipitation_probability");
                    if (times != null && temps != null) {
                        String currentTime = current.optString("time", "");
                        String currentHour = currentTime.length() >= 13 ? currentTime.substring(0, 13) : "";
                        int currentHourIndex = -1;
                        for (int i = 0; i < times.length(); i++) {
                            String hourlyTime = times.optString(i, "");
                            String hourlyHour = hourlyTime.length() >= 13 ? hourlyTime.substring(0, 13) : hourlyTime;
                            if (!currentHour.isEmpty() && currentHour.equals(hourlyHour)) {
                                currentHourIndex = i;
                                break;
                            }
                        }
                        // Open-Meteo returns the whole local day starting at 00:00.
                        // Start after the current hour, not at midnight.
                        if (currentHourIndex >= 0) {
                            StringBuilder forecast = new StringBuilder();
                            int available = Math.min(times.length(), temps.length());
                            for (int hourAhead = 1; hourAhead <= 3; hourAhead++) {
                                int i = currentHourIndex + hourAhead;
                                if (i >= available) break;
                                if (forecast.length() > 0) forecast.append(". ");
                                forecast.append(forecastHourLabel(hourAhead, language)).append(": ")
                                        .append(Math.round(temps.optDouble(i))).append(" fok");
                                if (probs != null && i < probs.length() && !probs.isNull(i)) {
                                    forecast.append(", ").append(precipitationProbabilityLabel(language)).append(" ")
                                            .append(probs.optInt(i)).append(" ").append(percentLabel(language));
                                }
                            }
                            nextHours = forecast.toString();
                        }
                    }
                }
                String speech = makeSpeech(language, temp, feels, humidity, wind, rain, condition, nextHours);
                String details = speech;
                callback.onSuccess(speech, details);
            } catch (Exception e) {
                callback.onError(e.getMessage() == null ? "Weather request failed" : e.getMessage());
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }


    private static String forecastHourLabel(int hoursAhead, String lang) {
        if ("hu".equals(lang)) {
            if (hoursAhead == 1) return "Egy óra múlva";
            if (hoursAhead == 2) return "Két óra múlva";
            return "Három óra múlva";
        }
        if ("de".equals(lang)) return "In " + hoursAhead + (hoursAhead == 1 ? " Stunde" : " Stunden");
        if ("ru".equals(lang)) return "Через " + hoursAhead + " ч";
        return "In " + hoursAhead + (hoursAhead == 1 ? " hour" : " hours");
    }

    private static String precipitationProbabilityLabel(String lang) {
        if ("hu".equals(lang)) return "a csapadék valószínűsége";
        if ("de".equals(lang)) return "Niederschlagswahrscheinlichkeit";
        if ("ru".equals(lang)) return "вероятность осадков";
        return "precipitation probability";
    }

    private static String percentLabel(String lang) {
        if ("hu".equals(lang)) return "százalék";
        if ("de".equals(lang)) return "Prozent";
        if ("ru".equals(lang)) return "процентов";
        return "percent";
    }

    private static String makeSpeech(String lang, double temp, double feels, int humidity,
                                     double wind, double rain, String condition, String forecast) {
        String t = Double.isNaN(temp) ? "?" : String.valueOf(Math.round(temp));
        String f = Double.isNaN(feels) ? "?" : String.valueOf(Math.round(feels));
        String w = Double.isNaN(wind) ? "?" : String.valueOf(Math.round(wind));
        String r = Double.isNaN(rain) ? "?" : String.valueOf(rain);
        if ("hu".equals(lang)) return "Aktuális időjárás. " + condition + ". Hőmérséklet " + t + " fok, hőérzet " + f + " fok. Páratartalom " + humidity + " százalék. Szél " + w + " kilométer per óra. Csapadék " + r + " milliméter. A következő órák: " + forecast;
        if ("de".equals(lang)) return "Aktuelles Wetter. " + condition + ". Temperatur " + t + " Grad, gefühlt " + f + " Grad. Luftfeuchtigkeit " + humidity + " Prozent. Wind " + w + " Kilometer pro Stunde. Niederschlag " + r + " Millimeter. Die nächsten Stunden: " + forecast;
        if ("ru".equals(lang)) return "Текущая погода. " + condition + ". Температура " + t + " градусов, ощущается как " + f + ". Влажность " + humidity + " процентов. Ветер " + w + " километров в час. Осадки " + r + " миллиметров. Ближайшие часы: " + forecast;
        return "Current weather. " + condition + ". Temperature " + t + " degrees, feels like " + f + ". Humidity " + humidity + " percent. Wind " + w + " kilometers per hour. Precipitation " + r + " millimeters. Next hours: " + forecast;
    }

    private static String condition(int code, String lang) {
        String hu, en, de, ru;
        if (code == 0) { hu="derült"; en="clear"; de="klar"; ru="ясно"; }
        else if (code <= 3 && code >= 1) { hu="változóan felhős"; en="partly cloudy"; de="teilweise bewölkt"; ru="переменная облачность"; }
        else if (code == 45 || code == 48) { hu="ködös"; en="foggy"; de="neblig"; ru="туман"; }
        else if (code >= 51 && code <= 67) { hu="szitálás vagy eső"; en="drizzle or rain"; de="Nieselregen oder Regen"; ru="морось или дождь"; }
        else if (code >= 71 && code <= 77) { hu="havazás"; en="snow"; de="Schnee"; ru="снег"; }
        else if (code >= 80 && code <= 82) { hu="zápor"; en="showers"; de="Regenschauer"; ru="ливень"; }
        else if (code >= 95) { hu="zivatar"; en="thunderstorm"; de="Gewitter"; ru="гроза"; }
        else { hu="változó időjárás"; en="variable conditions"; de="wechselhaft"; ru="переменная погода"; }
        if ("hu".equals(lang)) return hu;
        if ("de".equals(lang)) return de;
        if ("ru".equals(lang)) return ru;
        return en;
    }

    public void shutdown() { executor.shutdownNow(); }
}
