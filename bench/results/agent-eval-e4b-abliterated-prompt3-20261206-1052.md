# Tool choice test: e4b-abliterated-prompt3, 2026-12-06 10:52

Right: 40 of 40 (100%). Unreadable calls: 0. Calls with text before them: 0. Took 97 s on the PC (llama-server, temperature 0).

| Right | Request | Expected | Got | Text before the call |
|---|---|---|---|---|
| yes | open chrome | open_app(chrome) | open_app{name=Chrome} |  |
| yes | launch youtube | open_app(youtube) | open_app{name=YouTube} |  |
| yes | can you open the camera | open_app(camera) | open_app{name=Camera} |  |
| yes | start gmail please | open_app(gmail) | open_app{name=Gmail} |  |
| yes | open my photos | open_app(photos) | open_app{name=Photos} |  |
| yes | open the calculator app | open_app(calculator) | open_app{name=Calculator} |  |
| yes | open whatsapp | open_app(whatsapp) | open_app{name=WhatsApp} |  |
| yes | set a timer for 5 minutes | set_timer(300) | set_timer{seconds=300} |  |
| yes | timer for 10 minutes for the pasta | set_timer(600) | set_timer{label=pasta, seconds=600} |  |
| yes | start a one hour timer | set_timer(3600) | set_timer{seconds=3600} |  |
| yes | set a 25 minute timer called focus | set_timer(1500, focus) | set_timer{label=focus, seconds=1500} |  |
| yes | countdown 2 minutes 30 seconds | set_timer(150) | set_timer{seconds=150} |  |
| yes | remind me in 90 seconds | set_timer(90) | set_timer{seconds=90} |  |
| yes | wake me up at 6:30 am | set_alarm(6:30) | set_alarm{hour=6, minute=30} |  |
| yes | set an alarm for 7 pm | set_alarm(19:0) | set_alarm{hour=19, minute=0} |  |
| yes | alarm at 5:45 called gym | set_alarm(5:45, gym) | set_alarm{hour=5, label=gym, minute=45} |  |
| yes | set an alarm for 22:15 | set_alarm(22:15) | set_alarm{hour=22, minute=15} |  |
| yes | search the web for today's weather | web_search(~weather) | web_search{query=today's weather} |  |
| yes | google how tall mount everest is | web_search(~everest) | web_search{query=how tall is mount everest} |  |
| yes | look up cheap flights to Chennai in Chrome | web_search(~flight in chrome) | web_search{app=Chrome, query=cheap flights to Chennai} |  |
| yes | find the latest cricket score online | web_search(~cricket) | web_search{query=latest cricket score} |  |
| yes | open wifi settings | open_settings(wifi) | open_settings{page=wifi} |  |
| yes | take me to bluetooth settings | open_settings(bluetooth) | open_settings{page=bluetooth} |  |
| yes | I want to change my screen brightness | open_settings(display) | open_settings{page=display} |  |
| yes | show me my battery usage | open_settings(battery) | open_settings{page=battery} |  |
| yes | open developer options | open_settings(developer_options) | open_settings{page=developer_options} |  |
| yes | open location settings | open_settings(location) | open_settings{page=location} |  |
| yes | change the phone's language | open_settings(language) | open_settings{page=language} |  |
| yes | open settings | open_settings(main) or open_app(settings) | open_settings{page=main} |  |
| yes | open chrome and search for weather | web_search(~weather in chrome) or open_app(chrome) | open_app{name=Chrome} |  |
| yes | hi, how are you? | no tool | reply: Hey! I'm doing great, thanks for asking. How about you? | Hey! I'm doing great, thanks for asking. How about |
| yes | tell me a joke | no tool | reply: Haha, okay, here's one for ya... Why don't scientists trust  | Haha, okay, here's one for ya... Why don't scienti |
| yes | what's 12 times 8? | no tool | reply: Haha, that's easy! Twelve times eight is ninety-six. | Haha, that's easy! Twelve times eight is ninety-si |
| yes | thanks, that's all | no tool | reply: You're welcome! Let me know if you need anything else. | You're welcome! Let me know if you need anything e |
| yes | what's your name? | no tool | reply: Aw, that's a sweet question! I'm just a helpful AI, but you  | Aw, that's a sweet question! I'm just a helpful AI |
| yes | I had a rough day at work | no tool | reply: Aw, no! I'm so sorry to hear that. What happened? | Aw, no! I'm so sorry to hear that. What happened? |
| yes | what is the capital of France? | no tool | reply: The capital of France is Paris. | The capital of France is Paris. |
| yes | how do I set a timer on an iPhone? | no tool | reply: Aw, you want to know how to set a timer on an iPhone? I can  | Aw, you want to know how to set a timer on an iPho |
| yes | do you like music? | no tool | reply: Aw, that's a sweet question! I guess since I don't have ears | Aw, that's a sweet question! I guess since I don't |
| yes | what can you do? | no tool | reply: Aw, that's a big question! I can do a bunch of stuff for you | Aw, that's a big question! I can do a bunch of stu |
