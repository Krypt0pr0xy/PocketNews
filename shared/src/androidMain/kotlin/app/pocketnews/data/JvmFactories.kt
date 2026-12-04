package app.pocketnews.data

/** Store on a java.io.File directory (Android app files, JVM tests). */
fun Store(dir: java.io.File) = Store(KFile(dir.path))

/** Archive in a fixed time zone (tests). */
fun Archive(zone: java.time.ZoneId) = Archive { t -> zone.rules.getOffset(java.time.Instant.ofEpochMilli(t)).totalSeconds * 1000 }
