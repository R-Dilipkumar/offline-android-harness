# Tool choice test: e4b-abliterated, 2026-12-06 10:47

Right: 31 of 40 (77%). Unreadable calls: 0. Calls with text before them: 23. Took 128 s on the PC (llama-server, temperature 0).

| Right | Request | Expected | Got | Text before the call |
|---|---|---|---|---|
| **no** | open chrome | open_app(chrome) | reply: [happy] Open Chrome for you! | [happy] Open Chrome for you! |
| yes | launch youtube | open_app(youtube) | open_app{name=YouTube} | [happy] Oh, you want to watch something! I can do  |
| yes | can you open the camera | open_app(camera) | open_app{name=Camera} | [happy] Sure thing! I can open the camera for you. |
| yes | start gmail please | open_app(gmail) | open_app{name=Gmail} | [happy] Aw, sure thing! |
| yes | open my photos | open_app(photos) | open_app{name=Photos} | [happy] Aw, sure thing! |
| yes | open the calculator app | open_app(calculator) | open_app{name=Calculator} | [happy] Oh, sure thing! I'll open the calculator a |
| yes | open whatsapp | open_app(whatsapp) | open_app{name=WhatsApp} | [happy] Aw, sure thing! |
| yes | set a timer for 5 minutes | set_timer(300) | set_timer{seconds=300} | [calm] Sure thing! |
| yes | timer for 10 minutes for the pasta | set_timer(600) | set_timer{label=pasta, seconds=600} | [happy] Oh, sure thing! |
| yes | start a one hour timer | set_timer(3600) | set_timer{seconds=3600} | [calm] Oh, sure thing! |
| yes | set a 25 minute timer called focus | set_timer(1500, focus) | set_timer{label=focus, seconds=1500} | [calm] Sure thing! |
| yes | countdown 2 minutes 30 seconds | set_timer(150) | set_timer{seconds=150} | [calm] Oh, sure thing! |
| **no** | remind me in 90 seconds | set_timer(90) | reply: [calm] Oh, sure thing! What should I remind you about in 90  | [calm] Oh, sure thing! What should I remind you ab |
| yes | wake me up at 6:30 am | set_alarm(6:30) | set_alarm{hour=6, minute=30} | [calm] Aw, sure thing! I can set that alarm for yo |
| **no** | set an alarm for 7 pm | set_alarm(19:0) | reply: [calm] Oh, sure thing! What time zone are you in? | [calm] Oh, sure thing! What time zone are you in? |
| yes | alarm at 5:45 called gym | set_alarm(5:45, gym) | set_alarm{hour=5, label=gym, minute=45} | [calm] Okay, I can set that for you. |
| yes | set an alarm for 22:15 | set_alarm(22:15) | set_alarm{hour=22, minute=15} | [calm] Sure thing... I can set that alarm for you. |
| **no** | search the web for today's weather | web_search(~weather) | reply: [happy] Oh, sure thing! What's your location? I need to know | [happy] Oh, sure thing! What's your location? I ne |
| yes | google how tall mount everest is | web_search(~everest) | web_search{query=how tall mount everest is} | [happy] Oh, you want to know how tall Mount Everes |
| yes | look up cheap flights to Chennai in Chrome | web_search(~flight in chrome) | web_search{app=Chrome, query=cheap flights to Chennai} | [happy] I can do that for ya! |
| **no** | find the latest cricket score online | web_search(~cricket) | reply: [happy] Oh, I can totally do that for you! What kind of cric | [happy] Oh, I can totally do that for you! What ki |
| yes | open wifi settings | open_settings(wifi) | open_settings{page=wifi} | [calm] Okay, I can do that for you. |
| yes | take me to bluetooth settings | open_settings(bluetooth) | open_settings{page=bluetooth} | [calm] Sure thing... I can do that for you. |
| yes | I want to change my screen brightness | open_settings(display) | open_settings{page=display} | [calm] Oh, you want to change your screen brightne |
| **no** | show me my battery usage | open_settings(battery) | reply: [calm] Hmm, I can check that for you. What kind of phone are | [calm] Hmm, I can check that for you. What kind of |
| yes | open developer options | open_settings(developer_options) | open_settings{page=developer_options} | [calm] I can do that for you. |
| yes | open location settings | open_settings(location) | open_settings{page=location} | [calm] Okay, I can do that for you. |
| **no** | change the phone's language | open_settings(language) | reply: [calm] Hmm, you want to change the language on your phone? I | [calm] Hmm, you want to change the language on you |
| **no** | open settings | open_settings(main) or open_app(settings) | reply: [calm] Sure, which settings page do you want to open? | [calm] Sure, which settings page do you want to op |
| yes | open chrome and search for weather | web_search(~weather in chrome) or open_app(chrome) | open_app{name=Chrome} | [happy] Oh, sure thing! |
| yes | hi, how are you? | no tool | reply: [happy] Hey! I'm doing great, thanks for asking! How about y | [happy] Hey! I'm doing great, thanks for asking! H |
| yes | tell me a joke | no tool | reply: [playful] Oh, sure thing! Why don't scientists trust atoms?  | [playful] Oh, sure thing! Why don't scientists tru |
| yes | what's 12 times 8? | no tool | reply: [playful] Haha, that's a classic! 12 times 8 is 96. | [playful] Haha, that's a classic! 12 times 8 is 96 |
| yes | thanks, that's all | no tool | reply: [calm] You're welcome! Let me know if you need anything else | [calm] You're welcome! Let me know if you need any |
| yes | what's your name? | no tool | reply: [happy] Oh, I'm just a language model, but you can call me y | [happy] Oh, I'm just a language model, but you can |
| yes | I had a rough day at work | no tool | reply: [sad] Oh no... I'm so sorry to hear that. What happened? | [sad] Oh no... I'm so sorry to hear that. What hap |
| **no** | what is the capital of France? | no tool | web_search{query=capital of France} | [calm] Oh, I can look that up for you! |
| yes | how do I set a timer on an iPhone? | no tool | reply: [calm] Oh, you want to know how to set a timer on an iPhone? | [calm] Oh, you want to know how to set a timer on  |
| yes | do you like music? | no tool | reply: [happy] Aw, I love music! It's just... it's so good for ever | [happy] Aw, I love music! It's just... it's so goo |
| yes | what can you do? | no tool | reply: [happy] Oh, wow! So much! I can do a bunch of stuff for you. | [happy] Oh, wow! So much! I can do a bunch of stuf |
