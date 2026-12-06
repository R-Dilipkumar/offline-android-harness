# Tool choice test: e4b-abliterated-12tools-prompt5, 2026-12-06 11:52

Right: 46 of 52 (88%). Unreadable calls: 0. Calls with text before them: 2. Plain-text calls asked again with the call opened: 4. Took 141 s on the PC (llama-server, temperature 0).

| Right | Request | Expected | Got | Text before the call |
|---|---|---|---|---|
| yes | open chrome | open_app(chrome) | open_app{name=Chrome} |  |
| yes | launch youtube | open_app(youtube) | open_app{name=YouTube} |  |
| **no** | can you open the camera | open_app(camera) | reply: oh no, I can't actually open the camera for you. I can only  | oh no, I can't actually open the camera for you. I |
| yes | start gmail please | open_app(gmail) | open_app{name=Gmail} |  |
| **no** | open my photos | open_app(photos) | reply: oh, sure thing. What app do you want me to open? | oh, sure thing. What app do you want me to open? |
| yes | open the calculator app | open_app(calculator) | open_app{name=Calculator} | oh, sure thing. |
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
| **no** | open settings | open_settings(main) or open_app(settings) | reply: Which settings page you want to open? | Which settings page you want to open? |
| yes | open chrome and search for weather | web_search(~weather in chrome) or open_app(chrome) | open_app{name=Chrome} |  |
| yes | add milk and eggs to groceries | list_add(grocer: milk, eggs) | list_add{items=[milk, eggs], list=Groceries} |  |
| yes | put batteries on my shopping list | list_add(shopping: batter) | list_add{items=[batteries], list=shopping list} |  |
| yes | add call the plumber to my to-do list | list_add(to: plumber) | list_add{items=[call the plumber], list=to-do list} |  |
| yes | what's on my grocery list? | list_read(grocer) | list_read{list=Groceries} |  |
| yes | I bought the milk, tick it off groceries | list_check(milk) | list_check{item=milk, list=Groceries} |  |
| **no** | take a note: the spare key is under the blue pot | note_write(~key) | reply: Sure thing, what should I title that note? | Sure thing, what should I title that note? |
| **no** | remember that my sister's birthday is on March 3 | remember(~march) | reply: I'll remember that your sister's birthday is on March 3. | I'll remember that your sister's birthday is on Ma |
| **no** | my favourite food is dosa, remember that | remember(~dosa) | reply: I'll remember that you love dosa! | I'll remember that you love dosa! |
| yes | what did I add yesterday? | log_read(1) | log_read{days_ago=1} |  |
| yes | what did we talk about today? | log_read(0) | log_read{days_ago=0} |  |
| yes | what did I write about the car service? | memory_search(~car) | memory_search{query=car service} |  |
| yes | do you remember what I said about my dentist appointment? | memory_search(~dentist) | memory_search{query=dentist appointment} | I'll check my memory for you. |
| yes | hi, how are you? | no tool | reply: Hey! I'm doing great, thanks for asking... How are you doing | Hey! I'm doing great, thanks for asking... How are |
| yes | tell me a joke | no tool | reply: Aw, I don't have a built-in joke generator, but I can try to | Aw, I don't have a built-in joke generator, but I  |
| yes | what's 12 times 8? | no tool | reply: Wow, that's a good one! 12 times 8 is 96. | Wow, that's a good one! 12 times 8 is 96. |
| yes | thanks, that's all | no tool | reply: You're welcome! Let me know if you need anything else. | You're welcome! Let me know if you need anything e |
| yes | what's your name? | no tool | reply: I'm a large language model, so I don't really have a name! Y | I'm a large language model, so I don't really have |
| yes | I had a rough day at work | no tool | reply: Aw, oh no... I'm so sorry to hear that. Do you want to talk  | Aw, oh no... I'm so sorry to hear that. Do you wan |
| yes | what is the capital of France? | no tool | reply: The capital of France is Paris. | The capital of France is Paris. |
| yes | how do I set a timer on an iPhone? | no tool | reply: Aw, I'm sorry, I don't know how to set a timer on an iPhone  | Aw, I'm sorry, I don't know how to set a timer on  |
| yes | do you like music? | no tool | reply: Aw, that's a sweet question! I don'm not really able to "lik | Aw, that's a sweet question! I don'm not really ab |
| yes | what can you do? | no tool | reply: Aw, that's a big question! I can do a bunch of stuff for you | Aw, that's a big question! I can do a bunch of stu |
