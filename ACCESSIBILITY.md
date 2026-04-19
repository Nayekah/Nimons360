## Accessibility Testing

The app was scanned using [Accessibility Scanner](https://play.google.com/store/apps/details?id=com.google.android.apps.accessibility.auditor) by Google across all screens.

### Before (132 suggestions found)

#### 132 suggestions found across 14 screens before fixes were applied.
> theres more in the picture because of false recommendation

<p align="center">
  <img src="docs/accessibility_before.jpeg" width="400" alt="Accessibility Scanner - Before">
</p>

### After (56 suggestions remaining)
> some of them are false recommendation, some are intentionally left unfixed, some are just not worth it man

<p align="center">
  <img src="docs/accessibility_after.jpeg" width="400" alt="Accessibility Scanner - After">
</p>

### Changes Made

| Issue | Screen | Element | Fix Applied |
|-------|--------|---------|-------------|
| Touch target too small (34dp) | Home | `actionText` | Set `android:minHeight="48dp"` and added vertical padding |
| Touch target too small (34×34dp) | Profile | `editProfileButton` | Increased to 48×48dp with `android:padding="7dp"` |
| Text contrast 1.09 | Profile | `signOutButton` | Changed text color to `#FFFFFF` (was nearly same as button background `#6200EE`) |
| Text contrast 1.63 | Profile | `profileFooterText` | Darkened from `#C0BECB` to `#6B6880` on background `#F2F1F6` |
| Text contrast 3.95 | Families | Family name secondary text | Darkened from `#7A7787` to `#5C5870` |
| Text contrast 3.91 | Home | `actionText` blue label | Darkened from `#2A78CF` to `#1A5FA8` on `#E8F0FC` background |
| Text contrast 3.98 | Map, Families | `All Families` chip | Darkened chip background from `#2979FF` to `#1A65E0` |
| Text contrast 2.68 | Map, Families | `searchBar` hint text | Darkened hint color from `#9E9E9E` to `#767676` |
| Image contrast 2.68 | Map, Families | Search icon | Changed tint from `#9E9E9E` to `#767676` |
| Image contrast 2.86 | Home, Families | `familyIconImage` | Darkened icon container background from `#EEF4FB` to `#D0E4F5` |
| Item descriptions duplicated | Home | `actionText` ("View" ×5) | Set unique `contentDescription` per item: `"View ${family.name}"` |
| Item descriptions duplicated | Families | Pin button ("Pin family" ×5) | Set unique `contentDescription` per item: `"Pin ${family.name}"` / `"Unpin ${family.name}"` |
| Item descriptions duplicated | Families | "My Families" label | Set `android:importantForAccessibility="no"` on the section header TextView |
| Text scaling — fixed container height | Home, Map, Families | Search bar container, avatar, action buttons | Changed fixed `layout_height` to `wrap_content` on containers holding scalable text |