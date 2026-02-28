# Bluetooth Notifications
An android app setup to connect to bluetooth devices to notify when notifications have been received.

## Building

### Verify Connected Devices
`adb devices`

### Build and Install to connected device
`./gradlew installDebug`

### Assemble Only
`./gradlew assembleDebug`

### Debug on connected devices
`adb logcat --pid=$(adb shell pidof -s dev.titusmoore.btnotifications)`
