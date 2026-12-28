"""Run on Windows or macOS. These tests exercise configuration and reject malformed bundles."""
from pathlib import Path
import plistlib
import shutil
import struct
import subprocess
import sys
import tempfile
import unittest

import verify_integrated as check

ROOT = Path(__file__).resolve().parents[2]


class PersonalBuildTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.folder = Path(temp.name)

    def test_base_build_has_no_entitlements_or_embedded_widget(self):
        spec = (ROOT / 'iosApp/project.yml').read_text()
        app = spec.split('  Limusic:\n', 1)[1].split('\n  LimusicWidget:', 1)[0]
        self.assertNotIn('CODE_SIGN_ENTITLEMENTS:', app)
        self.assertNotIn('target: LimusicWidget', app)
        self.assertNotIn('LIMUSIC_CARPLAY', app)
        self.assertNotIn('LIMUSIC_WIDGETS', app)
        self.assertIn('TARGETED_DEVICE_FAMILY: "1,2"', spec)
        self.assertIn('IPHONEOS_DEPLOYMENT_TARGET: "17.0"', spec)
        check.source_policy(ROOT)

    def test_widgets_are_opt_in(self):
        spec = (ROOT / 'iosApp/project-widgets.yml').read_text()
        self.assertIn('target: LimusicWidget', spec)
        self.assertIn('CODE_SIGN_ENTITLEMENTS: Limusic.entitlements', spec)
        self.assertIn('LIMUSIC_WIDGETS', spec)
        self.assertNotIn('LIMUSIC_CARPLAY', spec)

    def test_widget_group_accepts_personal_id_only_if_both_targets_match(self):
        shared = self.folder / 'SharedWidget'
        shared.mkdir()
        (shared / 'WidgetSnapshot.swift').write_text('    static let group = "group.test.personal"')
        for product in ('Limusic', 'LimusicWidget'):
            path = self.folder / f'{product}.entitlements'
            path.write_bytes(plistlib.dumps({'com.apple.security.application-groups': ['group.test.personal']}))
        check.verify_widget_group(self.folder)
        path.write_bytes(plistlib.dumps({'com.apple.security.application-groups': ['group.test.other']}))
        with self.assertRaisesRegex(ValueError, 'LimusicWidget'):
            check.verify_widget_group(self.folder)

    def test_carplay_has_only_its_own_entitlement(self):
        (self.folder / 'Limusic').mkdir()
        for name in ('prepare-carplay.py', 'Limusic/Info.plist'):
            shutil.copyfile(ROOT / 'iosApp' / name, self.folder / name)
        subprocess.run([sys.executable, str(self.folder / 'prepare-carplay.py')], check=True)
        generated = self.folder / '.carplay'
        permissions = plistlib.loads((generated / 'Limusic.entitlements').read_bytes())
        self.assertEqual(permissions, {'com.apple.developer.carplay-audio': True})
        info = plistlib.loads((generated / 'Info.plist').read_bytes())
        configuration = info['UIApplicationSceneManifest']['UISceneConfigurations']
        self.assertIn('CPTemplateApplicationSceneSessionRoleApplication', configuration)
        check.verify_app_modes(info)

    def test_standalone_verifier_rejects_extensions_and_wrong_platform(self):
        app = self.folder / 'Limusic.app'
        app.mkdir()
        info = plistlib.loads((ROOT / 'iosApp/Limusic/Info.plist').read_bytes())
        info.update(CFBundleExecutable='Limusic', CFBundleIdentifier='com.simohypers.limusic',
                    CFBundleShortVersionString='0.3.1', CFBundleVersion='5', MinimumOSVersion='17.0')
        (app / 'Info.plist').write_bytes(plistlib.dumps(info))
        header = struct.pack('<8I', 0xFEEDFACF, 0x0100000C, 0, 2, 1, 24, 0, 0)
        binary = app / 'Limusic'
        binary.write_bytes(header + struct.pack('<6I', 0x32, 24, 2, 17 << 16, 26 << 16, 0))
        binary.chmod(0o755)
        # Windows has no POSIX executable bit on an extensionless file.
        if sys.platform != 'win32':
            check.verify_device_app(app, widgets=False)
        check.verify_device_executable(binary)
        (app / 'PlugIns' / 'Unexpected.appex').mkdir(parents=True)
        with self.assertRaisesRegex(ValueError, 'extension'):
            check.verify_app(app, widgets=False)
        binary.write_bytes(header + struct.pack('<6I', 0x32, 24, 7, 17 << 16, 26 << 16, 0))
        with self.assertRaisesRegex(ValueError, 'device platform'):
            check.verify_device_executable(binary)


if __name__ == '__main__':
    unittest.main()
