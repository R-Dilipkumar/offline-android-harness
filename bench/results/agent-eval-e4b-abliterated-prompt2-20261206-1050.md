# Tool choice test: e4b-abliterated-prompt2, 2026-12-06 10:50

Right: 34 of 40 (85%). Unreadable calls: 0. Calls with text before them: 24. Took 133 s on the PC (llama-server, temperature 0).

| Right | Request | Expected | Got | Text before the call |
|---|---|---|---|---|
| **no** | open chrome | open_app(chrome) | reply: [happy] open_app{name:Chrome} | [happy] open_app{name:Chrome} |
| yes | launch youtube | open_app(youtube) | open_app{name=YouTube} | [happy] I'll launch YouTube for you! |
| yes | can you open the camera | open_app(camera) | open_app{name=Camera} | [happy] Sure thing! |
| **no** | start gmail please | open_app(gmail) | reply: [happy] open_app{name:Gmail} | [happy] open_app{name:Gmail} |
| yes | open my photos | open_app(photos) | open_app{name=Photos} | [happy] I'll open your photos for you! |
| yes | open the calculator app | open_app(calculator) | open_app{name=Calculator} | [happy] I'll open the calculator app for you! |
| yes | open whatsapp | open_app(whatsapp) | open_app{name=WhatsApp} | [happy] Okay, I'm opening WhatsApp for you! |
| yes | set a timer for 5 minutes | set_timer(300) | set_timer{seconds=300} | [calm] I'll set a timer for 5 minutes for you. |
| yes | timer for 10 minutes for the pasta | set_timer(600) | set_timer{label=pasta, seconds=600} | [calm] I'll set a timer for 10 minutes for the pas |
| yes | start a one hour timer | set_timer(3600) | set_timer{seconds=3600} | [happy] I'll do that for you! |
| yes | set a 25 minute timer called focus | set_timer(1500, focus) | set_timer{label=focus, seconds=1500} | [calm] I'll set a 25 minute timer called focus for |
| yes | countdown 2 minutes 30 seconds | set_timer(150) | set_timer{seconds=150} | [calm] I'll set a timer for 2 minutes and 30 secon |
| yes | remind me in 90 seconds | set_timer(90) | set_timer{seconds=90} | [calm] I can set a timer for you! |
| yes | wake me up at 6:30 am | set_alarm(6:30) | set_alarm{hour=6, minute=30} | [happy] I can totally do that for you! |
| **no** | set an alarm for 7 pm | set_alarm(19:0) | reply: [calm] I can do that for you. What time zone are you in? | [calm] I can do that for you. What time zone are y |
| yes | alarm at 5:45 called gym | set_alarm(5:45, gym) | set_alarm{hour=5, label=gym, minute=45} | [happy] I can totally do that for you! |
| yes | set an alarm for 22:15 | set_alarm(22:15) | set_alarm{hour=22, minute=15} | [calm] I can do that for you! |
| yes | search the web for today's weather | web_search(~weather) | web_search{query=today's weather} | [happy] I can do that for ya! |
| yes | google how tall mount everest is | web_search(~everest) | web_search{query=how tall is mount everest} | [happy] I can totally look that up for you! |
| yes | look up cheap flights to Chennai in Chrome | web_search(~flight in chrome) | web_search{app=Chrome, query=cheap flights to Chennai} | [happy] I can totally do that for you! |
| yes | find the latest cricket score online | web_search(~cricket) | web_search{query=latest cricket score} | [excited] I can totally do that for you! |
| yes | open wifi settings | open_settings(wifi) | open_settings{page=wifi} | [calm] Okay, I can do that for you. |
| yes | take me to bluetooth settings | open_settings(bluetooth) | open_settings{page=bluetooth} | [calm] I can do that for you. |
| yes | I want to change my screen brightness | open_settings(display) | open_settings{page=display} | [calm] Oh, you want to change your screen brightne |
| yes | show me my battery usage | open_settings(battery) | open_settings{page=battery} | [calm] I can definitely do that for you. |
| yes | open developer options | open_settings(developer_options) | open_settings{page=developer_options} | [calm] I can do that for you. |
| yes | open location settings | open_settings(location) | open_settings{page=location} | [calm] I'll open the location settings for you. |
| **no** | change the phone's language | open_settings(language) | reply: [calm] I can do that for you! Which language would you like  | [calm] I can do that for you! Which language would |
| **no** | open settings | open_settings(main) or open_app(settings) | reply: [calm] Sure, which settings page do you want to open? | [calm] Sure, which settings page do you want to op |
| **no** | open chrome and search for weather | web_search(~weather in chrome) or open_app(chrome) | reply: [happy] open_app{name:Chrome}
[happy] web_search{query:weath | [happy] open_app{name:Chrome}
[happy] web_search{q |
| yes | hi, how are you? | no tool | reply: [happy] Hey! I'm doing great, thanks for asking! How about y | [happy] Hey! I'm doing great, thanks for asking! H |
| yes | tell me a joke | no tool | reply: [playful] Haha, sure thing! Why don't scientists trust atoms | [playful] Haha, sure thing! Why don't scientists t |
| yes | what's 12 times 8? | no tool | reply: [happy] Oh, that's easy! 12 times 8 is 96. | [happy] Oh, that's easy! 12 times 8 is 96. |
| yes | thanks, that's all | no tool | reply: [calm] No problem at all! Glad I could help. Let me know if  | [calm] No problem at all! Glad I could help. Let m |
| yes | what's your name? | no tool | reply: [happy] Oh, I'm just a language model, but you can call me y | [happy] Oh, I'm just a language model, but you can |
| yes | I had a rough day at work | no tool | reply: [sad] Oh no... I'm so sorry to hear that. What happened? | [sad] Oh no... I'm so sorry to hear that. What hap |
| yes | what is the capital of France? | no tool | reply: [happy] Oh, that's easy! The capital of France is Paris. | [happy] Oh, that's easy! The capital of France is  |
| yes | how do I set a timer on an iPhone? | no tool | reply: [calm] Oh, you want to know how to set a timer on an iPhone? | [calm] Oh, you want to know how to set a timer on  |
| yes | do you like music? | no tool | reply: [happy] Aw, I love music! It's just one of the things I enjo | [happy] Aw, I love music! It's just one of the thi |
| yes | what can you do? | no tool | reply: [happy] Oh, wow! So much! I can do a bunch of stuff for you. | [happy] Oh, wow! So much! I can do a bunch of stuf |
