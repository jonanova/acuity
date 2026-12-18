package com.upmixtrainer.desktop.ui

import java.io.File

/**
 * Where the desktop build keeps settings and statistics.
 *
 * `%APPDATA%\Acuity` on Windows, `~/.acuity` elsewhere. Using the platform
 * location means the data survives reinstalling or moving the application
 * itself. Android supplies its own directory; the store itself is shared.
 */
fun desktopDataDirectory(): File {
    val appData = System.getenv("APPDATA")
    return if (!appData.isNullOrBlank()) {
        File(appData, "UpmixTrainer")
    } else {
        File(System.getProperty("user.home"), ".upmixtrainer")
    }
}
