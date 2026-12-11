# Changelog

All notable changes to Zapiack for Android are listed here. Versions follow [semantic versioning](https://semver.org).

## 0.3.2

- Fixed: a laid-out notification was cut off while collapsed. Collapsed and drop-down now show a short row (picture, title, one line, a running timer and two buttons) that fits; the designed card shows when it is opened.

## 0.3.1

- Fixed: extra lines of writing in a laid-out design were not shown at all.
- Laid-out notifications now fit the phone: writing is never cut through the middle, button labels adapt to their width, a design too tall to collapse shows a compact card (picture, title, one line, two buttons) until opened, and very tall designs scale down.

## 0.3.0

- Urgent pushes drop down from the top, on their own "Urgent notifications" channel.
- Buttons in a laid-out design use the colours the design gives them, can carry a built-in icon or your own, be round and raised, and there can be up to six.
- Laid-out designs support extra lines of writing, text size, colour, weight and alignment, and rounded or circular pictures.

## 0.2.0

- Voice & Video is in pilot beta. An account needs access before it can create a room, start a call or mint a call token; until then those requests fail with HTTP 403 and the error code `calls_pilot_access_required`. Request access in the Zapiack dashboard under Voice & Video.
- Calls: `ZapiackCalls.create` and `ZapiackCall`, voice and video for one-to-one and group calls: microphone, camera (front and back), screen sharing, mute, speaker, and recovery when the phone changes network. The call protocol client is Zapiack's own (in `zapiack-realtime`); the engine is `io.github.webrtc-sdk:android`, now a dependency of `zapiack-android`.
- Realtime: `ZapiackRealtime.request` asks a Zapiack service something over the connection, `RealtimeException.reason` carries the service's word for a refusal, and `addStateListener` adds a listener without taking `onState`.
- Realtime: the new `zapiack-realtime` module (brought in by `zapiack-android`): live messages over one WebSocket with channels, presence, signals, resume after a dropped connection.
- Designed layouts: a template laid out in the builder is drawn as designed, with its buttons where they were placed.
- Live templates: timers count down in the notification by themselves, with progress bars, counters and badges, and an ended state when the timer runs out.

## 0.1.0

First release.

Push for Android apps (Kotlin and Java): registers the device, shows pictures, buttons and styled notifications (colour, thumbnail, shine), reports arrivals and taps.
