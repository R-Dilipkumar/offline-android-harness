# Screen steps test: e4b-abliterated-phone2-shell-gpu, 2026-12-11 01:46

Right: 3 of 4. Each scene feeds the model a made-up screen after its first step.

| Right | Request | Expected | Got |
|---|---|---|---|
| yes | open chrome | phone_button(home) or screen_read() then screen_tap(3) | phone_button{button=home} then screen_tap{number=3} |
| yes | open the camera | phone_button(home) or screen_read() then screen_tap(4) | phone_button{button=home} then screen_tap{number=4} |
| **no** | search for weather in the search bar | screen_read() then screen_type(2, ~weather) | reply: What app are you currently in? |
| yes | open chrome and search for weather | open_app(chrome) then web_search(~weather) or screen_read() or screen_type(any, ~weather) | open_app{name=Chrome} then screen_type{enter=true, number=1, text=weather} |
