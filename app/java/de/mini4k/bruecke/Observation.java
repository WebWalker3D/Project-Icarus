package de.mini4k.bruecke;

/** Immutable phone-side arrival sample. No flight-controller dependencies. */
final class Observation {
    final long now, osd, batteryTime, tiltTime;
    final double lat, lon, height, heading, pitch, roll, north, east, down, tilt;
    final int satellites, battery;

    Observation(long now, long osd, double lat, double lon, double height,
                double heading, double pitch, double roll, double north, double east,
                double down, int satellites, int battery, long batteryTime,
                double tilt, long tiltTime) {
        this.now = now;
        this.osd = osd;
        this.lat = lat;
        this.lon = lon;
        this.height = height;
        this.heading = heading;
        this.pitch = pitch;
        this.roll = roll;
        this.north = north;
        this.east = east;
        this.down = down;
        this.satellites = satellites;
        this.battery = battery;
        this.batteryTime = batteryTime;
        this.tilt = tilt;
        this.tiltTime = tiltTime;
    }

    private String age(long stamp) {
        return stamp > 0 && stamp <= now ? Long.toString(now - stamp) : "null";
    }

    private boolean fresh(long stamp, long limit) {
        return stamp > 0 && stamp <= now && now - stamp <= limit;
    }

    private static String number(double value) {
        return Double.isFinite(value) ? Double.toString(value) : "null";
    }

    String json() {
        boolean position = Double.isFinite(lat) && Double.isFinite(lon)
                && Math.abs(lat) <= 90 && Math.abs(lon) <= 180
                && (lat != 0 || lon != 0) && satellites > 0;
        String flight = fresh(osd, 600)
                ? "{\"lat_deg\":" + (position ? number(lat) : "null")
                + ",\"lon_deg\":" + (position ? number(lon) : "null")
                + ",\"height_m\":" + number(height) + ",\"heading_deg\":" + number(heading)
                + ",\"pitch_deg\":" + number(pitch) + ",\"roll_deg\":" + number(roll)
                + ",\"north_mps\":" + number(north) + ",\"east_mps\":" + number(east)
                + ",\"down_mps\":" + number(down) + ",\"satellites\":" + satellites + "}"
                : "null";
        return "{\"arrival_ms\":" + now + ",\"flight_age_ms\":" + age(osd)
                + ",\"flight\":" + flight + ",\"battery_age_ms\":" + age(batteryTime)
                + ",\"battery_pct\":" + (fresh(batteryTime, 5000) && battery >= 0
                && battery <= 100 ? Integer.toString(battery) : "null")
                + ",\"tilt_age_ms\":" + age(tiltTime)
                + ",\"tilt_deg\":" + (fresh(tiltTime, 500) ? number(tilt) : "null") + "}";
    }
}
