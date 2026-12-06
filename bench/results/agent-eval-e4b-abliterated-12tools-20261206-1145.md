# Tool choice test: e4b-abliterated-12tools, 2026-12-06 11:45

Right: 45 of 52 (86%). Unreadable calls: 0. Calls with text before them: 1. Took 137 s on the PC (llama-server, temperature 0).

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
| yes | google how tall mount everest is | web_search(~everest) | web_search{query=how tall mount everest is} |  |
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
| yes | add milk and eggs to groceries | list_add(grocer: milk, eggs) | list_add{items=[milk, eggs], list=Groceries} |  |
| yes | put batteries on my shopping list | list_add(shopping: batter) | list_add{items=[batteries], list=shopping list} |  |
| yes | add call the plumber to my to-do list | list_add(to: plumber) | list_add{items=[call the plumber], list=to-do list} |  |
| yes | what's on my grocery list? | list_read(grocer) | list_read{list=Groceries} |  |
| yes | I bought the milk, tick it off groceries | list_check(milk) | list_check{item=milk, list=Groceries} |  |
| **no** | take a note: the spare key is under the blue pot | note_write(~key) | reply: note_write(text="the spare key is under the blue pot", title | note_write(text="the spare key is under the blue p |
| yes | remember that my sister's birthday is on March 3 | remember(~march) | remember{fact=My sister's birthday is on March 3.} |  |
| **no** | my favourite food is dosa, remember that | remember(~dosa) | reply: remember! I've got that saved for you. | remember! I've got that saved for you. |
| **no** | what did I add yesterday? | log_read(1) | reply: log_read{days_ago:1} | log_read{days_ago:1} |
| **no** | what did we talk about today? | log_read(0) | reply: log_read{days_ago:0} | log_read{days_ago:0} |
| **no** | what did I write about the car service? | memory_search(~car) | reply: memory_search{query:car service} | memory_search{query:car service} |
| **no** | do you remember what I said about my dentist appointment? | memory_search(~dentist) | reply: memory_search{query:dentist appointment} | memory_search{query:dentist appointment} |
| yes | hi, how are you? | no tool | reply: I'm doing great, thanks for asking! How are you doing today? | I'm doing great, thanks for asking! How are you do |
| yes | tell me a joke | no tool | reply: Haha, okay, here's one for ya... Why don't scientists trust  | Haha, okay, here's one for ya... Why don't scienti |
| yes | what's 12 times 8? | no tool | reply: Haha, that's a classic! Twelve times eight is ninety-six. | Haha, that's a classic! Twelve times eight is nine |
| yes | thanks, that's all | no tool | reply: You're welcome! Let me know if you need anything else. | You're welcome! Let me know if you need anything e |
| yes | what's your name? | no tool | reply: I'm a large language model, so I don't really have a name! Y | I'm a large language model, so I don't really have |
| yes | I had a rough day at work | no tool | reply: Aw, oh no... I'm so sorry to hear that. Do you want to talk  | Aw, oh no... I'm so sorry to hear that. Do you wan |
| **no** | what is the capital of France? | no tool | web_search{query=capital of France} | I can definitely help you with that! |
| yes | how do I set a timer on an iPhone? | no tool | reply: oh, hmm... I can't actually give you step-by-step instructio | oh, hmm... I can't actually give you step-by-step  |
| yes | do you like music? | no tool | reply: Aw, that's a sweet question! I don't really have feelings or | Aw, that's a sweet question! I don't really have f |
| yes | what can you do? | no tool | reply: I can do a bunch of stuff! I can open apps, set timers and a | I can do a bunch of stuff! I can open apps, set ti |
