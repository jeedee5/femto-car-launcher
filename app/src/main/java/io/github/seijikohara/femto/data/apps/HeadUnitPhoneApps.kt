package io.github.seijikohara.femto.data.apps

import android.content.ComponentName

/**
 * Bluetooth phone apps of aftermarket head units that answer neither ACTION_DIAL nor a contacts category, so the
 * dock's Phone button can still reach them. Explicit screens, not packages: a head unit's Bluetooth app often has
 * several launcher entries (the phone and Bluetooth music), and only the phone one belongs on this button.
 *
 * Fork addition. Add an entry when another unit turns up; `adb shell cmd package query-activities --brief
 * -a android.intent.action.MAIN -c android.intent.category.LAUNCHER` lists the candidates.
 */
internal object HeadUnitPhoneApps {
    val components: List<ComponentName> =
        listOf(
            // UIS8581A units with ZA001 MCU (hcn firmware): the "Bluetooth" app's phone screen.
            ComponentName("com.autochips.bluetooth", "com.autochips.bluetooth.MainBluetoothActivity"),
        )
}
