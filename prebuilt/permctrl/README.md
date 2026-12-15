# Patched PermissionController

`PermissionController.zip` is the LineageOS 20 Waydroid PermissionController APK
(`com.android.permissioncontroller`, versionCode 330000000) with two changes:

- `GrantPermissionsActivity` uses the full-screen `Theme.DeviceDefault.NoActionBar`
  family in both light and dark resources instead of the stock floating
  `Theme.DeviceDefault.*.Dialog.Alert` theme. Floating windows with surface insets
  render as sheared/corrupted content under the rootless Waydroid compositor; the
  full-screen permission activity renders correctly.
- `android:hardwareAccelerated` is enabled on `GrantPermissionsActivity`.

The APK is signed with the AOSP platform test key (`platform.pk8` /
`platform.x509.pem`), matching test-keys Waydroid images. Do not inject it into an
image signed with a different platform key: the package would lose its platform
permissions. The rootless prep copies this file from `libvine_permctrl.so` over
the image's PermissionController APK and `VineVMManager` removes the stale
package-cache entry so PackageManager rescans it on boot.

To regenerate it, decode the stock APK with its matching `framework-res.apk`,
change the `GrantPermissions` style in `res/values/styles.xml` and
`res/values-night/styles.xml` to the full-screen theme, rebuild, and sign with
the platform test key.
