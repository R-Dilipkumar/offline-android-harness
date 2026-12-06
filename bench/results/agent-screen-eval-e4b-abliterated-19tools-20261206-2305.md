# Screen steps test: e4b-abliterated-19tools, 2026-12-06 23:05

Right: 1 of 4. Each scene feeds the model a made-up screen after its first step.

| Right | Request | Expected | Got |
|---|---|---|---|
| **no** | open chrome | phone_button(home) or screen_read() then screen_tap(3) | reply: I can't open apps directly, but I can search for things for  |
| **no** | open the camera | phone_button(home) or screen_read() then screen_tap(4) | phone_button{button=quick_settings} |
| yes | search for weather in the search bar | screen_read() then screen_type(2, ~weather) | screen_read{} then screen_type{enter=true, number=2, text=weather} |
| **no** | open chrome and search for weather | open_app(chrome) then web_search(~weather) or screen_read() | open_app{name=Chrome} then screen_type{enter=true, number=1, text=weather} |
