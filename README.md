# CameraRoll API and Commands

Discord Server: https://discord.gg/DSxXCapHvm

CameraRoll provides per-player screen rotation for Paper 26.3 through a plugin-controlled resource-pack post effect.
Its known limitation is that the hand/item being held does not remain in the initial position; this is a Minecraft shader issue, as splitting the hand entity from other entities is currently not possible in 26.3. https://modrinth.com/plugin/rolling-camera-rotation *(link may be delayed in working)*

**I built this because it always irritated me how people said it was impossible and we would never get a rolling camera - well, now someone can create flying dragons properly.** And with thanks to JoeFly's https://modrinth.com/resourcepack/upside-down resource pack inspiration.

**Watch it work:** https://youtu.be/KV5ikNyKw-w
## Recommended view mode

Prefer `RollViewMode.WIDE` for normal integrations.

`WIDE` temporarily expands the individual player's client FOV before rotating the frame. This lets Minecraft render more real scenery and reduces the amount that must be cropped away. It usually/should feel better for Elytra flight, vehicles, dragons and cinematic movement because the player retains more awareness of their surroundings.

Use `CROP` when predictable frame filling is more important than retaining the wider scene. Crop always fills the display, but it must zoom into the rendered image at angled rotations and therefore hides more of the surroundings.

Wide-angle rendering requires the player's **FOV Effects** setting to be above zero. Check `isWideFovAvailable()` if you need to verify that the server-side wide-FOV integration is available. `WIDE_BLUR` remains only as a legacy API alias; new integrations should use `WIDE`.

## Adding CameraRoll as a dependency

Add CameraRoll to your plugin's `plugin.yml`:

```yaml
depend: [CameraRoll]
```

If CameraRoll is optional:

```yaml
softdepend: [CameraRoll]
```

Maven dependency:

```xml
<dependency>
    <groupId>camera-roll</groupId>
    <artifactId>camera-roll</artifactId>
    <version>0.1.0-SNAPSHOT</version>
    <scope>provided</scope>
</dependency>
```

The CameraRoll artefact must be available through your Maven/Gradle repository or installed into your local Maven/Gradle repository. I used Maven as a preference.

## Getting the API

```java
import dev.cameraroll.api.CameraRoll;
import dev.cameraroll.api.CameraRollApi;

CameraRollApi cameraRoll = CameraRoll.api();
```

CameraRoll is also registered through Paper's services manager:

```java
CameraRollApi cameraRoll = getServer()
    .getServicesManager()
    .load(CameraRollApi.class);
```

## Setting a player's roll

Immediate rotation:

```java
import dev.cameraroll.api.RollViewMode;

cameraRoll.setRoll(player, 90.0, RollViewMode.WIDE);
```

Smooth rotation using the default easing:

```java
import java.time.Duration;

cameraRoll.setRoll(
    player,
    180.0,
    Duration.ofSeconds(1),
    RollViewMode.WIDE
);
```

## Custom animation easing

```java
import dev.cameraroll.api.Easing;
import dev.cameraroll.api.RollViewMode;
import java.time.Duration;

cameraRoll.animateRoll(
    player,
    360.0,
    Duration.ofMillis(900),
    Easing.EASE_IN_OUT_CUBIC,
    RollViewMode.WIDE
);
```

Available easing values:

- `Easing.LINEAR`
- `Easing.EASE_IN_OUT_CUBIC`

## Resetting rotation

Immediate reset:

```java
cameraRoll.reset(player);
```

Smooth reset:

```java
cameraRoll.reset(player, Duration.ofSeconds(1));
```

## Reading player state

```java
double degrees = cameraRoll.getRoll(player);
RollViewMode mode = cameraRoll.getViewMode(player);
boolean wideAvailable = cameraRoll.isWideFovAvailable();
```

## Post-effect API

```java
cameraRoll.applyPostEffect(player);
cameraRoll.refreshPostEffect(player);
cameraRoll.removePostEffect(player);
cameraRoll.resetPostEffects(player);

boolean active = cameraRoll.hasPostEffect(player);
```

- `applyPostEffect` adds CameraRoll's post effect to the player.
- `refreshPostEffect` removes and reapplies it, which is useful after a resource-pack reload.
- `removePostEffect` removes the visual post effect without otherwise changing the stored roll state.
- `resetPostEffects` stops CameraRoll for that player, discards their active roll, restores their normal client FOV and removes CameraRoll's post effect.
- `hasPostEffect` reports whether CameraRoll's effect is currently applied.

CameraRoll only removes its own post effect. It does not clear effects owned by other plugins.

## Resource-pack API

```java
cameraRoll.sendResourcePack(player);
cameraRoll.sendResourcePackLink(player);

var info = cameraRoll.getResourcePackInfo();
String provider = info.provider();
var downloadUrl = info.downloadUrl();
var detectedPlugins = info.detectedPlugins();
```

When Nexo is installed, CameraRoll uses Nexo's merged resource pack and live download URL.

## Command duration format

Commands accept the following duration forms:

- `500ms` - 500 milliseconds
- `1s` - one second
- `20t` - 20 server ticks, approximately one second
- A bare number is treated as ticks for compatibility.

The optional player can be an online player name or `self`. If omitted by a player, the command targets the sender.

## Commands

### Set rotation

```text
/cameraroll set [player] <degrees> [duration] [crop|wide]
```

Sets or animates a player's camera roll. The duration defaults to immediate and the view mode defaults to crop when omitted.

Examples:

```text
/cameraroll set self 90 1s wide
/cameraroll set Rezann_ 180 20t crop
/cameraroll set Rezann_ -90 500ms wide
```

### Reset rotation

```text
/cameraroll reset [player] [duration]
```

Returns the player to zero roll, either immediately or over the supplied duration.

```text
/cameraroll reset self 1s
```

### Run the demo

```text
/cameraroll demo [player] [duration] [crop|wide]
```

Runs one complete 360-degree rotation. The default duration is four seconds and the default view mode is wide.

```text
/cameraroll demo self 4s wide
```

### Manage the post effect

```text
/cameraroll posteffect [player] <apply|remove|refresh|reset|status>
```

- `apply` - applies CameraRoll's post effect.
- `remove` - removes the visual post effect.
- `refresh` - removes and reapplies the effect.
- `reset` - stops the roll, restores normal FOV and removes the effect.
- `status` - shows whether the effect is currently active.

```text
/cameraroll posteffect self refresh
/cameraroll posteffect Reezarn_ reset
```

### Manage the resource pack

```text
/cameraroll pack [player] [link|send|status]
```

- `link` - sends the player a clickable resource-pack download link.
- `send` - asks the active provider, such as Nexo, to send the pack.
- `status` - shows the provider, URL availability and detected related plugins.

```text
/cameraroll pack self link
/cameraroll pack Rezann_ send
```

## Elytra barrel-roll example

The included example is disabled by default. Enable it in `plugins/CameraRoll/config.yml`:

```yaml
examples:
  elytra-barrel-roll:
    enabled: true
    duration-ticks: 18
    cooldown-ticks: 24
    degrees: 360.0
    view-mode: wide
    invert-strafe-direction: false
```

While gliding, press the swap-hands key (`F` by default) to perform a barrel roll. Holding left or right chooses the direction. The example uses the public CameraRoll API.

## Threading

Call API methods involving players from Paper's main server thread. CameraRoll manages the per-tick animation after the initial call.
