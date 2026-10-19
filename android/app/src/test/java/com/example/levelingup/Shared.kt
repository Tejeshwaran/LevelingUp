// Test helper: reads files from /shared (unit tests run from android/app, so it is two folders up).
package com.example.levelingup

import com.example.levelingup.domain.Ids
import com.example.levelingup.domain.MissionRules
import com.example.levelingup.domain.SharedConfig
import java.io.File

internal fun sharedFile(path: String) = File("../../shared/$path").readText()

internal val missionConfig = SharedConfig.mission(sharedFile("mission.json"))
internal val ids = Ids(missionConfig.id_namespace)
internal val rules = MissionRules(missionConfig, ids)
