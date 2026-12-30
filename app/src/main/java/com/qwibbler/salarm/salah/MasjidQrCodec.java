package com.qwibbler.salarm.salah;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;

import androidx.annotation.NonNull;

import com.batoulapps.adhan.CalculationMethod;
import com.batoulapps.adhan.Madhab;
import com.qwibbler.salarm.utils.LogUtils;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Encodes and decodes Masjid definitions and prayer events to/from a compact QR code format.
 */
public class MasjidQrCodec {

    public static final String SCHEME_PREFIX = "https://salarm.meafar.com/mc?";

    private static final Map<CalculationMethod, String> CALC_TO_CODE = new EnumMap<>(CalculationMethod.class);
    private static final Map<String, CalculationMethod> CODE_TO_CALC = new HashMap<>();

    private static final Map<SalahType, String> SALAH_TYPE_TO_CODE = new EnumMap<>(SalahType.class);
    private static final Map<String, SalahType> CODE_TO_SALAH_TYPE = new HashMap<>();

    private static final Map<RelationalRule.AnchorEvent, String> ANCHOR_TO_CODE = new EnumMap<>(RelationalRule.AnchorEvent.class);
    private static final Map<String, RelationalRule.AnchorEvent> CODE_TO_ANCHOR = new HashMap<>();

    static {
        addCalcMapping(CalculationMethod.MUSLIM_WORLD_LEAGUE, "mwl");
        addCalcMapping(CalculationMethod.EGYPTIAN, "egy");
        addCalcMapping(CalculationMethod.KARACHI, "kr");
        addCalcMapping(CalculationMethod.UMM_AL_QURA, "uaq");
        addCalcMapping(CalculationMethod.DUBAI, "dub");
        addCalcMapping(CalculationMethod.MOON_SIGHTING_COMMITTEE, "msc");
        addCalcMapping(CalculationMethod.NORTH_AMERICA, "na");
        addCalcMapping(CalculationMethod.KUWAIT, "kwt");
        addCalcMapping(CalculationMethod.QATAR, "qtr");
        addCalcMapping(CalculationMethod.SINGAPORE, "sg");
        addCalcMapping(CalculationMethod.OTHER, "oth");

        addSalahTypeMapping(SalahType.FAJR, "f");
        addSalahTypeMapping(SalahType.SUNRISE, "s");
        addSalahTypeMapping(SalahType.DHUHR, "d");
        addSalahTypeMapping(SalahType.ASR, "a");
        addSalahTypeMapping(SalahType.MAGHRIB, "m");
        addSalahTypeMapping(SalahType.ISHA, "i");
        addSalahTypeMapping(SalahType.JUMA, "j");
//        Removing Tahajjud for now, as probably too complex to add for something so unuseful
//        addSalahTypeMapping(SalahType.TAHAJJUD, "t");

        addAnchorMapping(RelationalRule.AnchorEvent.FAJR, "f");
        addAnchorMapping(RelationalRule.AnchorEvent.SUNRISE, "s");
        addAnchorMapping(RelationalRule.AnchorEvent.DHUHR, "d");
        addAnchorMapping(RelationalRule.AnchorEvent.ASR_SHAFI, "as");
        addAnchorMapping(RelationalRule.AnchorEvent.ASR_HANAFI, "ah");
        addAnchorMapping(RelationalRule.AnchorEvent.MAGHRIB, "m");
        addAnchorMapping(RelationalRule.AnchorEvent.ISHA, "i");
//        Removing Tahajjud for now, as probably too complex to add for something so unuseful
//        addAnchorMapping(RelationalRule.AnchorEvent.TAHAJJUD, "t");
        CODE_TO_ANCHOR.put("a", RelationalRule.AnchorEvent.ASR_HANAFI);
    }

    private static void addCalcMapping(CalculationMethod method, String code) {
        CALC_TO_CODE.put(method, code);
        CODE_TO_CALC.put(code, method);
    }

    private static void addSalahTypeMapping(SalahType type, String code) {
        SALAH_TYPE_TO_CODE.put(type, code);
        CODE_TO_SALAH_TYPE.put(code, type);
    }

    private static void addAnchorMapping(RelationalRule.AnchorEvent anchor, String code) {
        ANCHOR_TO_CODE.put(anchor, code);
        CODE_TO_ANCHOR.put(code, anchor);
    }

    /**
     * Encodes a Masjid and its events into a compact QR code string, skipping 'tz' if it matches autoderived timezone.
     */
    public static String encode(Context context, Masjid masjid, List<MasjidEvent> events) {
        if (masjid == null) return "Salarm";

        StringBuilder sb = new StringBuilder(SCHEME_PREFIX);
        Map<String, String> params = new LinkedHashMap<>();

        // Name
        if (masjid.name != null && !masjid.name.trim().isEmpty()) {
            params.put("n", encodeUriComponent(masjid.name.trim()));
        }

        // Lat / Long
        params.put("loc", String.format(Locale.US, "%.5f,%.5f", masjid.latitude, masjid.longitude));

        // Timezone (only if non-null and differs from location-derived timezone)
        if (masjid.timezoneId != null && !masjid.timezoneId.trim().isEmpty()) {
            String autoTz = null;
            if (context != null) {
                SalahUtils.OfflineCity autoCity = SalahUtils.findNearestOfflineCity(context, masjid.latitude, masjid.longitude);
                if (autoCity != null) {
                    autoTz = autoCity.timezoneId;
                }
            }
            if (autoTz == null || !masjid.timezoneId.trim().equals(autoTz)) {
                params.put("tz", encodeUriComponent(masjid.timezoneId.trim()));
            }
        }

        // Calculation Method
        if (masjid.calcMethod != null && SalahUtils.parseCustomCalcMethod(masjid.calcMethod) != null) {
            params.put("c", masjid.calcMethod.trim());
        } else {
            CalculationMethod calcMethod = masjid.getCalculationMethod(context);
            if (calcMethod != null) {
                String code = CALC_TO_CODE.get(calcMethod);
                if (code != null) {
                    params.put("c", code);
                }
            }
        }

        // Madhab
        if (masjid.madhab != null) {
            String mCode = "HANAFI".equalsIgnoreCase(masjid.madhab.trim()) ? "h" : "s";
            params.put("m", mCode);
        }

        // High Latitude Rule
        if (masjid.highLatitudeRule != null && !masjid.highLatitudeRule.trim().isEmpty()) {
            String hlStr = masjid.highLatitudeRule.trim().toUpperCase(Locale.US);
            switch (hlStr) {
                case "MIDDLE_OF_THE_NIGHT" -> params.put("hl", "m");
                case "SEVENTH_OF_THE_NIGHT" -> params.put("hl", "s");
                case "TWILIGHT_ANGLE" -> params.put("hl", "t");
            }
        }

        // Intervals
        if (masjid.intervalsCount == 3) {
            params.put("i", masjid.boundary1 + "," + masjid.boundary2);
        } else {
            params.put("i", String.valueOf(masjid.boundary1 > 0 ? masjid.boundary1 : 15));
        }

        // Events
        if (events != null && !events.isEmpty()) {
            List<String> encodedEvents = new ArrayList<>();
            for (MasjidEvent event : events) {
                String eventCode = encodeMasjidEvent(event);
                if (eventCode != null && !eventCode.isEmpty()) {
                    encodedEvents.add(eventCode);
                }
            }
            if (!encodedEvents.isEmpty()) {
                params.put("e", encodeUriComponent(String.join(";", encodedEvents)));
            }
        }

        boolean first = true;
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (!first) sb.append("&");
            sb.append(entry.getKey()).append("=").append(entry.getValue());
            first = false;
        }

        return sb.toString();
    }

    /**
     * Decodes a QR code string back into a Masjid object and its events using context for timezone fallback.
     */
    public static ParsedMasjidResult decode(Context context, String qrText) {
        if (qrText == null || qrText.trim().isEmpty()) {
            return null;
        }

        String content = qrText.trim();
        if ((content.startsWith("\"") && content.endsWith("\"")) || (content.startsWith("'") && content.endsWith("'"))) {
            if (content.length() >= 2) {
                content = content.substring(1, content.length() - 1).trim();
            }
        }


        if (!content.startsWith(SCHEME_PREFIX)) {
            return null;
        }

        int queryIdx = content.indexOf("?");
        if (queryIdx < 0) {
            return null;
        }

        content = content.substring(queryIdx + 1);

        Map<String, String> params = parseQueryParams(content);
        if (params.isEmpty()) {
            return null;
        }

        Masjid masjid = new Masjid();
        List<MasjidEvent> events = new ArrayList<>();

        // Name
        if (params.get("n") != null) {
            masjid.name = decodeUriComponent(params.get("n"));
        }

        // Location
        String loc = decodeUriComponent(params.get("loc"));
        if (loc != null) {
            String[] parts = loc.split(",");
            if (parts.length >= 2) {
                try {
                    masjid.latitude = Double.parseDouble(parts[0].trim());
                    masjid.longitude = Double.parseDouble(parts[1].trim());
                } catch (NumberFormatException ignored) {
                }
            }
        }

        // Timezone
        if (params.get("tz") != null) {
            masjid.timezoneId = decodeUriComponent(params.get("tz"));
        } else {
            SalahUtils.OfflineCity autoCity = context != null ? SalahUtils.findNearestOfflineCity(context, masjid.latitude, masjid.longitude) : null;
            masjid.timezoneId = autoCity != null ? autoCity.timezoneId : null;
        }

        // Calculation Method
        String cCode = params.get("c");
        if (cCode != null) {
            CalculationMethod calcEnum = CODE_TO_CALC.get(cCode);
            if (calcEnum != null) {
                masjid.calcMethod = calcEnum.name();
            } else if (SalahUtils.parseCustomCalcMethod(cCode) != null) {
                masjid.calcMethod = cCode.trim();
            } else {
                masjid.calcMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE.name();
            }
        } else {
            masjid.calcMethod = CalculationMethod.MUSLIM_WORLD_LEAGUE.name();
        }

        // Madhab
        masjid.madhab = "h".equalsIgnoreCase(params.get("m")) ? Madhab.HANAFI.name() : Madhab.SHAFI.name();

        // High Latitude Rule
        String hlCode = params.get("hl");
        if ("m".equalsIgnoreCase(hlCode)) {
            masjid.highLatitudeRule = "MIDDLE_OF_THE_NIGHT";
        } else if ("s".equalsIgnoreCase(hlCode)) {
            masjid.highLatitudeRule = "SEVENTH_OF_THE_NIGHT";
        } else if ("t".equalsIgnoreCase(hlCode)) {
            masjid.highLatitudeRule = "TWILIGHT_ANGLE";
        } else {
            masjid.highLatitudeRule = "AUTO";
        }

        // Intervals
        if (params.get("i") != null) {
            String iStr = decodeUriComponent(params.get("i"));
            if (iStr != null) {
                if (iStr.contains(",")) {
                    String[] parts = iStr.split(",");
                    masjid.intervalsCount = 3;
                    try {
                        masjid.boundary1 = Integer.parseInt(parts[0].trim());
                        masjid.boundary2 = Integer.parseInt(parts[1].trim());
                    } catch (NumberFormatException e) {
                        masjid.boundary1 = 10;
                        masjid.boundary2 = 20;
                    }
                } else {
                    masjid.intervalsCount = 2;
                    try {
                        masjid.boundary1 = Integer.parseInt(iStr.trim());
                        masjid.boundary2 = 31;
                    } catch (NumberFormatException e) {
                        masjid.boundary1 = 15;
                        masjid.boundary2 = 31;
                    }
                }
            }
        } else {
            masjid.intervalsCount = 2;
            masjid.boundary1 = 15;
            masjid.boundary2 = 31;
        }

        // Events
        if (params.get("e") != null) {
            String eventsStr = decodeUriComponent(params.get("e"));
            if (eventsStr != null) {
                String[] rawEvents = eventsStr.split(";");
                for (String rawEvent : rawEvents) {
                    MasjidEvent event = decodeMasjidEvent(rawEvent.trim());
                    if (event != null) {
                        events.add(event);
                    }
                }
            }
        }

        return new ParsedMasjidResult(masjid, events);
    }

    private static String encodeMasjidEvent(MasjidEvent event) {
        if (event == null || event.salahType == null || event.definition == null) return null;

        String typeCode = getSalahTypeCode(event.salahType);
        if (typeCode == null) return null;

        RelationalDefinition def = event.definition;
        if (def.isFixedTime) {
            return String.format(Locale.US, "%s:%02d:%02d", typeCode, def.fixedHour, def.fixedMinute);
        }

        StringBuilder sb = new StringBuilder();
        sb.append(typeCode).append(":");

        // Offset
        int offset = (def.calculation != null) ? def.calculation.offsetMinutes : 0;
        sb.append(String.format(Locale.US, "%+d", offset));

        // Extreme (l/e/null)
        Boolean extreme = getExtreme(def.anchor);
        if (Boolean.TRUE.equals(extreme)) {
            sb.append("l");
        } else if (Boolean.FALSE.equals(extreme)) {
            sb.append("e");
        }

        // Anchor
        String anchorCode = getAnchorCode(def.anchor != null ? def.anchor.basicEvent : null);
        sb.append(Objects.requireNonNullElse(anchorCode, typeCode));

        // Rounding
        if (def.calculation != null && def.calculation.roundingIntervalMinutes > 0 && def.calculation.roundingDirection != null) {
            sb.append("r");
            String dirCode = switch (def.calculation.roundingDirection) {
                case NEAREST -> "n";
                case UP -> "u";
                case DOWN -> "d";
            };
            sb.append(dirCode).append(def.calculation.roundingIntervalMinutes);

            // Adjustment (only allowed/encoded when rounding is present)
            if (def.calculation.adjustmentMinutes != 0) {
                sb.append("a").append(String.format(Locale.US, "%+d", def.calculation.adjustmentMinutes));
            }
        }

        return sb.toString();
    }

    private static MasjidEvent decodeMasjidEvent(String rawEvent) {
        if (rawEvent == null || !rawEvent.contains(":")) return null;

        String rawDecoded = decodeUriComponent(rawEvent).trim();
        String[] parts = rawDecoded.split(":", 2);
        String typeCode = parts[0].trim();
        String defStr = parts[1].trim();

        String salahType = parseSalahTypeCode(typeCode);
        if (salahType == null) return null;

        MasjidEvent event = new MasjidEvent();
        event.salahType = salahType;
        event.isSelected = true;
        event.isManuallyDeselected = false;
        event.definition = new RelationalDefinition();

        // Check if fixed time e.g. 13:30
        if (defStr.contains(":")) {
            String[] timeParts = defStr.split(":");
            if (timeParts.length >= 2) {
                try {
                    event.definition.isFixedTime = true;
                    event.definition.fixedHour = Integer.parseInt(timeParts[0].trim());
                    event.definition.fixedMinute = Integer.parseInt(timeParts[1].trim());
                    return event;
                } catch (NumberFormatException ignored) {
                }
            }
        }

        if (defStr.startsWith(" ")) {
            defStr = "+" + defStr.trim();
        }

        // Relational definition parsing using regex
        // Pattern: ([+-]?\d+)([le])?(as|ah|[fsdmia])(?:r([nud])(\d+)(?:a([+-]?\d+))?)?
        Pattern pattern = Pattern.compile("^([+-]?\\d+)([le])?(as|ah|[fsdmia])(?:r([nud])(\\d+)(?:a([+-]?\\d+))?)?$");
        Matcher matcher = pattern.matcher(defStr);

        if (!matcher.matches()) {
            return null;
        }

        try {
            String group1 = matcher.group(1);
            int offset = Integer.parseInt(group1 != null ? group1 : "0");
            String extreme = matcher.group(2);
            String anchorCode = matcher.group(3);
            String roundDir = matcher.group(4);
            String roundIntervalStr = matcher.group(5);
            String adjStr = matcher.group(6);

            event.definition.isFixedTime = false;
            if (event.definition.calculation == null) {
                event.definition.calculation = new RelationalCalculation();
            }
            event.definition.calculation.offsetMinutes = offset;

            if (event.definition.anchor == null) {
                event.definition.anchor = new RelationalAnchor();
            }

            if (extreme != null) {
                event.definition.anchor.isMax = "l".equalsIgnoreCase(extreme);
            } else {
                event.definition.anchor.isMax = false;
            }

            event.definition.anchor.basicEvent = parseAnchorCode(anchorCode);

            // Rounding
            if (roundDir != null && roundIntervalStr != null) {
                event.definition.calculation.roundingIntervalMinutes = Integer.parseInt(roundIntervalStr);
                event.definition.calculation.roundingDirection = switch (roundDir) {
                    case "u" -> RelationalRule.RoundingDirection.UP;
                    case "d" -> RelationalRule.RoundingDirection.DOWN;
                    default -> RelationalRule.RoundingDirection.NEAREST;
                };

                // Adjustment
                if (adjStr != null) {
                    event.definition.calculation.adjustmentMinutes = Integer.parseInt(adjStr);
                }
            }

            return event;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String getSalahTypeCode(String salahTypeStr) {
        SalahType type = SalahType.fromString(salahTypeStr);
        return (type != null) ? SALAH_TYPE_TO_CODE.get(type) : null;
    }

    private static String parseSalahTypeCode(String code) {
        if (code == null) return null;
        SalahType type = CODE_TO_SALAH_TYPE.get(code.toLowerCase(Locale.US));
        return (type != null) ? type.name() : null;
    }

    private static Boolean getExtreme(RelationalAnchor anchor) {
        if (anchor == null) return null;
        return anchor.isMax;
    }

    private static String getAnchorCode(RelationalRule.AnchorEvent event) {
        if (event == null) return null;
        return ANCHOR_TO_CODE.get(event);
    }

    private static RelationalRule.AnchorEvent parseAnchorCode(String code) {
        if (code == null) return RelationalRule.AnchorEvent.FAJR;
        RelationalRule.AnchorEvent anchor = CODE_TO_ANCHOR.get(code.toLowerCase(Locale.US));
        return (anchor != null) ? anchor : RelationalRule.AnchorEvent.FAJR;
    }

    private static Map<String, String> parseQueryParams(String url) {
        Map<String, String> params = new LinkedHashMap<>();
        int questionMarkIdx = url.indexOf('?');
        String queryStr = (questionMarkIdx >= 0) ? url.substring(questionMarkIdx + 1) : url;

        String[] pairs = queryStr.split("&");
        for (String pair : pairs) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String key = pair.substring(0, idx).trim();
                String value = pair.substring(idx + 1).trim();
                params.put(key, value);
            }
        }
        return params;
    }

    private static String encodeUriComponent(String value) {
        try {
            return URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            return value;
        }
    }

    private static String decodeUriComponent(String value) {
        if (value == null) return null;
        try {
            return URLDecoder.decode(value.replace("+", "%2B").replace("%20", "+"), StandardCharsets.UTF_8.name());
        } catch (Exception e) {
            return value;
        }
    }

    public static void fillMissingLocationDetails(Context context, Masjid masjid) {
        if (masjid == null) return;
        if ((masjid.cityName == null || masjid.cityName.trim().isEmpty()) ||
            (masjid.countryName == null || masjid.countryName.trim().isEmpty()) ||
            (masjid.address == null || masjid.address.trim().isEmpty())) {

            try {
                SalahUtils.OfflineCity match = SalahUtils.findNearestOfflineCity(context, masjid.latitude, masjid.longitude);
                if (match != null) {
                    if ((masjid.cityName == null || masjid.cityName.trim().isEmpty()) && match.name != null) {
                        masjid.cityName = match.name;
                    }
                    if (masjid.timezoneId == null || masjid.timezoneId.trim().isEmpty()) {
                        masjid.timezoneId = match.timezoneId;
                    }
                }

                if (Geocoder.isPresent()) {
                    Geocoder geocoder = new Geocoder(context, Locale.getDefault());
                    List<Address> addresses = geocoder.getFromLocation(masjid.latitude, masjid.longitude, 1);
                    if (addresses != null && !addresses.isEmpty()) {
                        Address addr = addresses.get(0);
                        if ((masjid.address == null || masjid.address.trim().isEmpty()) && addr.getAddressLine(0) != null) {
                            masjid.address = addr.getAddressLine(0);
                        }
                        if ((masjid.cityName == null || masjid.cityName.trim().isEmpty())) {
                            if (addr.getLocality() != null) masjid.cityName = addr.getLocality();
                            else if (addr.getSubAdminArea() != null) masjid.cityName = addr.getSubAdminArea();
                        }
                        if ((masjid.countryName == null || masjid.countryName.trim().isEmpty()) && addr.getCountryName() != null) {
                            masjid.countryName = addr.getCountryName();
                        }
                    }
                }
            } catch (Throwable e) {
                LogUtils.e("Failed to resolve missing location details", e);
            }
        }
    }

    @NonNull
    public static String getConfirmMessage(ParsedMasjidResult result) {
        String masjidName = result.masjid.name != null ? result.masjid.name : "Masjid";
        String details = "Name: " + masjidName;
        if (result.masjid.address != null && !result.masjid.address.isEmpty()) {
            details += "\n\nAddress: " + result.masjid.address;
        }
        details += "\n\nLat: " + result.masjid.latitude + ", Long: " + result.masjid.longitude;
        return "Would you like to add this Masjid to your Masjid database?\n\n" + details;
    }

    public record ParsedMasjidResult(Masjid masjid, List<MasjidEvent> events) {
    }
}
