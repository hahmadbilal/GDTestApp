Proof for: spike criteria 9 and 11 (Swift facade, non-Unity host, platform HTTP on iOS)
Date: 2026-12-16 13:11   Commit/build: 873ab32f5eadf0e6e734749dc1adc7aaa30cb474   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 873ab32f5ead && bash -c cd native && tools/ios-spike/run-on-simulator.sh

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | chore/spike-kmp-core |
| Working tree | clean |
| Duration | 14.1s |

## Output
```
=== objc-host
STATE {"v":1,"icon_visible":true,"icon_position":"top_left","experiment_id":"icon_position_test","variant":"left","close_delay_ms":3000,"last_error":null,"item_id":412,"store_id":"com.example.game2","store_url":null,"app_store_id":1234567890,"icon_url":"https://cdn.example.com/icon.png","creative_url":"https://cdn.example.com/promo.jpg","name":"Bubble Pop"}
START 1 player=player-1 version=0.1.0-spike
FINAL {"v":1,"icon_visible":true,"icon_position":"top_left","experiment_id":"icon_position_test","variant":"left","close_delay_ms":3000,"last_error":null,"item_id":412,"store_id":"com.example.game2","store_url":null,"app_store_id":1234567890,"icon_url":"https://cdn.example.com/icon.png","creative_url":"https://cdn.example.com/promo.jpg","name":"Bubble Pop"}
--- server saw:
REQUEST /v1/promo application/json {"app_key":"spike-key","player":"player-1","installed":[],"level":3,"sdk_version":"0.1.0-spike","platform":"ios","host":"native"}
=== swift-host
STATE visible=true position=top_right variant=control item=412 app_store_id=1234567890
START true version=0.1.0-spike
BAD_URL_REFUSED true
FINAL level=3 player=player-3 visible=true
--- server saw:
REQUEST /v1/promo application/json {"app_key":"spike-key","player":"player-3","installed":[],"level":3,"sdk_version":"0.1.0-spike","platform":"ios","host":"native"}
```
