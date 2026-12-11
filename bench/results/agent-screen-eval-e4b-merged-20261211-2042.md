# Screen steps test: e4b-merged, 2026-12-11 20:42

Right: 1 of 4. Each scene feeds the model a made-up screen after its first step.

| Right | Request | Expected | Got |
|---|---|---|---|
| **no** | open chrome | screen(press home) or screen(read) then screen(tap 3) | open_app{name=Chrome} |
| **no** | open the camera | screen(press home) or screen(read) then screen(tap 4) | screen{action=press, button=recent_apps} |
| **no** | search for weather in the search bar | screen(read) then screen(type 2, ~weather) | reply: What app are you currently in? |
| yes | open chrome and search for weather | open_app(chrome) then open(search ~weather) or screen(read) or screen(type any, ~weather) | open_app{name=Chrome} then open{action=search, target=weather} |
