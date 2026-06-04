package com.driezy.panelcalibrator

enum class RiskLevel {
    ReadOnly,
    ChangesDisplayState,
    WritesPanel,
    WritesEfs,
}

sealed interface PreparedCommand {
    val label: String
    val command: String
    val risk: RiskLevel

    data class Ready(
        override val label: String,
        override val command: String,
        override val risk: RiskLevel,
    ) : PreparedCommand

    data class Rejected(
        val reason: String,
    ) : PreparedCommand {
        override val label: String = "已拒绝"
        override val command: String = ""
        override val risk: RiskLevel = RiskLevel.ReadOnly
    }
}

object PanelCommands {
    private const val PocNode = "/sys/class/lcd/panel/poc"
    private const val PocOnOffNode = "/sys/class/lcd/panel/poc_onoff"
    private const val PocMcaNode = "/sys/class/lcd/panel/poc_mca"
    private const val PocDevice = "/dev/poc"
    private const val AfcDir = "/efs/afc"

    fun readStatus(): PreparedCommand.Ready {
        val script = """
            echo "[identity]"
            id
            echo "[model]"
            getprop ro.product.model
            echo "[device]"
            getprop ro.product.device
            for node in "$PocNode" "$PocOnOffNode" "$PocMcaNode" "$PocDevice" "$AfcDir/rewrited" "$AfcDir/apply_count" "$AfcDir/diff_data"; do
              echo "--- ${'$'}node"
              if [ -e "${'$'}node" ]; then
                ls -l "${'$'}node"
                if [ -f "${'$'}node" ] || [ -c "${'$'}node" ]; then
                  cat "${'$'}node" 2>&1 | head -c 4096
                  echo
                fi
              else
                echo "missing"
              fi
            done
        """.trimIndent()
        return PreparedCommand.Ready("只读扫描", script, RiskLevel.ReadOnly)
    }

    fun backupState(): PreparedCommand.Ready {
        val script = """
            out="/sdcard/PanelCalibratorBackup/${'$'}(date +%Y%m%d_%H%M%S)"
            mkdir -p "${'$'}out/meta" "${'$'}out/sysfs" "${'$'}out/dev" "${'$'}out/efs"

            {
              echo "[identity]"
              id
              echo "[model]"
              getprop ro.product.model
              echo "[device]"
              getprop ro.product.device
              echo "[fingerprint]"
              getprop ro.build.fingerprint
              echo "[kernel]"
              uname -a
              echo "[date]"
              date
            } > "${'$'}out/meta/identity.txt" 2>&1

            {
              echo "[poc sysfs listing]"
              ls -l /sys/class/lcd/panel/poc* 2>&1 || true
            } > "${'$'}out/meta/sysfs_poc_listing.txt"

            for node in /sys/class/lcd/panel/poc*; do
              [ -e "${'$'}node" ] || continue
              name="${'$'}(basename "${'$'}node")"
              {
                echo "path=${'$'}node"
                ls -l "${'$'}node" 2>&1 || true
                echo
                cat "${'$'}node" 2>&1 | head -c 16384
                echo
              } > "${'$'}out/sysfs/${'$'}name.txt" 2>&1
            done

            {
              echo "path=$PocDevice"
              if [ -e "$PocDevice" ]; then
                ls -l "$PocDevice" 2>&1 || true
                stat "$PocDevice" 2>&1 || true
              else
                echo "missing"
              fi
            } > "${'$'}out/dev/poc.metadata.txt" 2>&1

            if [ -d "$AfcDir" ]; then
              cp -a "$AfcDir" "${'$'}out/efs/afc" 2>"${'$'}out/efs/afc.copy.stderr" || true
              find "$AfcDir" -maxdepth 4 -print > "${'$'}out/efs/afc.find.txt" 2>&1 || true
              ls -lR "$AfcDir" > "${'$'}out/efs/afc.ls-lR.txt" 2>&1 || true
            else
              echo "missing $AfcDir" > "${'$'}out/efs/afc.missing.txt"
            fi

            {
              echo "backup=${'$'}out"
              echo "sysfs=/sys/class/lcd/panel/poc*"
              echo "dev=$PocDevice metadata only"
              echo "efs=$AfcDir"
            } > "${'$'}out/README.txt"

            echo "${'$'}out"
            find "${'$'}out" -maxdepth 3 -type f -print | sort
        """.trimIndent()
        return PreparedCommand.Ready("只读备份 AFC/POC 状态", script, RiskLevel.ReadOnly)
    }

    fun togglePoc(enabled: Boolean): PreparedCommand.Ready {
        val value = if (enabled) "1" else "0"
        return PreparedCommand.Ready(
            label = if (enabled) "开启 POC" else "关闭 POC",
            command = "printf '%s' '$value' > $PocOnOffNode",
            risk = RiskLevel.ChangesDisplayState,
        )
    }

    fun eraseVector(profile: PanelProfile): PreparedCommand {
        if (!profile.supported) {
            return PreparedCommand.Rejected("当前机型未匹配到已知 POC 向量尺寸，拒绝生成擦除命令。")
        }
        return PreparedCommand.Ready(
            label = "擦除/准备 POC 向量区",
            command = "printf '%s' '7 0 ${profile.vectorSize}' > $PocNode",
            risk = RiskLevel.WritesPanel,
        )
    }

    fun writeVector(path: String, profile: PanelProfile): PreparedCommand {
        val cleaned = path.trim()
        if (!profile.supported) {
            return PreparedCommand.Rejected("当前机型未匹配到已知 POC 向量尺寸，拒绝写入。")
        }
        if (!isAllowedVectorPath(cleaned)) {
            return PreparedCommand.Rejected("只允许从 /sdcard 或 /storage/emulated/0 读取 poc.vec，避免误写任意路径。")
        }

        val quotedPath = shellQuote(cleaned)
        val shortFirstWrite = if (profile.shortFirstWrite) {
            "printf '%s' '1' > $PocDevice\n"
        } else {
            ""
        }
        val script = """
            [ -f $quotedPath ] || { echo "Vector file missing: $cleaned"; exit 10; }
            size=${'$'}(wc -c < $quotedPath | tr -d ' ')
            [ "${'$'}size" = "${profile.vectorSize}" ] || { echo "Vector size mismatch: ${'$'}size != ${profile.vectorSize}"; exit 12; }
            $shortFirstWrite
            cat $quotedPath > $PocDevice
        """.trimIndent()
        return PreparedCommand.Ready("写入 POC 向量", script, RiskLevel.WritesPanel)
    }

    fun markRewritten(): PreparedCommand.Ready {
        val script = """
            mkdir -p "$AfcDir"
            printf '%s\n' "${'$'}(date +%Y%m%d)" > "$AfcDir/rewrited"
            ls -l "$AfcDir/rewrited"
            cat "$AfcDir/rewrited"
        """.trimIndent()
        return PreparedCommand.Ready("标记 AFC rewrited", script, RiskLevel.WritesEfs)
    }

    private fun isAllowedVectorPath(path: String): Boolean {
        return path == "/sdcard/poc.vec" ||
            path.startsWith("/sdcard/") ||
            path.startsWith("/storage/emulated/0/")
    }

    private fun shellQuote(value: String): String {
        return "'" + value.replace("'", "'\\''") + "'"
    }
}
