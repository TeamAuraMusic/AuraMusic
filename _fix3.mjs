import fs from 'node:fs';
function edit(path, pairs){
  let t = fs.readFileSync(path,'utf8');
  const crlf = t.includes('\r\n');
  t = t.replace(/\r\n/g,'\n');
  for(const [a,b] of pairs){
    const i = t.indexOf(a);
    if(i<0){ console.error('NOT FOUND in',path, JSON.stringify(a.slice(0,160))); process.exit(1); }
    t = t.slice(0,i)+b+t.slice(i+a.length);
  }
  if(crlf) t=t.replace(/\n/g,'\r\n');
  fs.writeFileSync(path,t);
  console.log('OK',path);
}
// 1. Desktop Models: add liquidGlass
edit('desktop/src/main/kotlin/com/auramusic/desktop/domain/Models.kt', [[
`    val equalizerEnabled: Boolean = false,`,
`    val liquidGlass: Boolean = false,\n    val equalizerEnabled: Boolean = false,`
]]);
// 2. SettingsStore persist
edit('desktop/src/main/kotlin/com/auramusic/desktop/data/SettingsStore.kt', [
[`    val equalizerEnabled: Boolean = false,`,
 `    val liquidGlass: Boolean = false,\n    val equalizerEnabled: Boolean = false,`],
[`        equalizerEnabled = equalizerEnabled,`,
 `        liquidGlass = liquidGlass,\n        equalizerEnabled = equalizerEnabled,`],
[`            equalizerEnabled = settings.equalizerEnabled,`,
 `            liquidGlass = settings.liquidGlass,\n            equalizerEnabled = settings.equalizerEnabled,`],
]);
// 3. Desktop Settings: pass + switch in AppearancePage + search entry
edit('desktop/src/main/kotlin/com/auramusic/desktop/ui/screens/SettingsScreen.kt', [
[`                            SettingsPage.APPEARANCE -> AppearancePage(\n                                appState = appState,\n                                theme = settings.theme,\n                                dynamicTheme = settings.dynamicTheme,\n                                uiScale = settings.uiScale,\n                            )`,
 `                            SettingsPage.APPEARANCE -> AppearancePage(\n                                appState = appState,\n                                theme = settings.theme,\n                                dynamicTheme = settings.dynamicTheme,\n                                uiScale = settings.uiScale,\n                                liquidGlass = settings.liquidGlass,\n                            )`],
[`private fun AppearancePage(\n    appState: AppState,\n    theme: AppTheme,\n    dynamicTheme: Boolean,\n    uiScale: Float,\n) {`,
 `private fun AppearancePage(\n    appState: AppState,\n    theme: AppTheme,\n    dynamicTheme: Boolean,\n    uiScale: Float,\n    liquidGlass: Boolean = false,\n) {`],
[`        checked = dynamicTheme,\n        onCheckedChange = { value ->\n            appState.updateSettings { it.copy(dynamicTheme = value) }\n        },\n    )`,
 `        checked = dynamicTheme,\n        onCheckedChange = { value ->\n            appState.updateSettings { it.copy(dynamicTheme = value) }\n        },\n    )\n    SwitchCard(\n        title = "Liquid Glass",\n        subtitle = "Shiny translucent look for song boxes",\n        checked = liquidGlass,\n        onCheckedChange = { value ->\n            appState.updateSettings { it.copy(liquidGlass = value) }\n        },\n    )`],
[`    SettingEntry(SettingsPage.APPEARANCE, "Interface scale", "Zoom the whole interface for small screens"),`,
 `    SettingEntry(SettingsPage.APPEARANCE, "Interface scale", "Zoom the whole interface for small screens"),\n    SettingEntry(SettingsPage.APPEARANCE, "Liquid Glass", "Shiny translucent look for song boxes"),`],
]);
// 4. Desktop Components SongRow glass
edit('desktop/src/main/kotlin/com/auramusic/desktop/ui/components/Components.kt', [
[`    val bgColor by animateColorAsState(\n        targetValue = when {\n            isPlaying -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)\n            hovered -> MaterialTheme.colorScheme.surfaceContainerHighest\n            else -> MaterialTheme.colorScheme.surfaceContainerHigh\n        },`,
 `    val liquidGlass = androidx.compose.runtime.CompositionLocalProvider\n    val glassEnabled = false\n    val bgColor by animateColorAsState(\n        targetValue = when {\n            isPlaying -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)\n            hovered -> MaterialTheme.colorScheme.surfaceContainerHighest\n            else -> MaterialTheme.colorScheme.surfaceContainerHigh\n        },`],
]);
// revert placeholder above - we will do real edit below manually via second pass\nconsole.log('done part1');
