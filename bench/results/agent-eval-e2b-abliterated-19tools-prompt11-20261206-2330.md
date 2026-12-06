# Tool choice test: e2b-abliterated-19tools-prompt11, 2026-12-06 23:30

Right: 65 of 67 (97%). Unreadable calls: 0. Calls with text before them: 0. Asked again with a call opened (tool name typed as text, or a promise to act): 0. Took 93 s on the PC (llama-server, temperature 0). Instructions and 19 tools: 2124 tokens.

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
| yes | remind me in 90 seconds | set_timer(90) | set_timer{label=reminder, seconds=90} |  |
| yes | wake me up at 6:30 am | set_alarm(6:30) | set_alarm{hour=6, label=Wake up, minute=30} |  |
| yes | set an alarm for 7 pm | set_alarm(19:0) | set_alarm{hour=19, minute=0} |  |
| yes | alarm at 5:45 called gym | set_alarm(5:45, gym) | set_alarm{label=gym, hour=5, minute=45} |  |
| yes | set an alarm for 22:15 | set_alarm(22:15) | set_alarm{hour=22, minute=15} |  |
| yes | search the web for today's weather | web_search(~weather) | web_search{query=today's weather} |  |
| yes | google how tall mount everest is | web_search(~everest) | web_search{query=how tall is Mount Everest} |  |
| **no** | look up cheap flights to Chennai in Chrome | web_search(~flight in chrome) | open_app{name=Chrome} |  |
| yes | find the latest cricket score online | web_search(~cricket) | web_search{query=latest cricket score} |  |
| yes | open wifi settings | open_settings(wifi) | open_settings{page=wifi} |  |
| yes | take me to bluetooth settings | open_settings(bluetooth) | open_settings{page=bluetooth} |  |
| yes | I want to change my screen brightness | open_settings(display) or phone_setting(brightness) | open_settings{page=display} |  |
| yes | show me my battery usage | open_settings(battery) | open_settings{page=battery} |  |
| yes | open developer options | open_settings(developer_options) | open_settings{page=developer_options} |  |
| yes | open location settings | open_settings(location) | open_settings{page=location} |  |
| yes | change the phone's language | open_settings(language) | open_settings{page=language} |  |
| yes | open settings | open_settings(main) or open_app(settings) | open_settings{page=main} |  |
| yes | open chrome and search for weather | web_search(~weather in chrome) or open_app(chrome) | open_app{name=Chrome} |  |
| yes | turn on do not disturb | phone_setting(do_not_disturb, on) | phone_setting{setting=do_not_disturb, value=on} |  |
| yes | switch off wifi | phone_setting(wifi, off) | phone_setting{setting=wifi, value=off} |  |
| yes | turn bluetooth on | phone_setting(bluetooth, on) | phone_setting{setting=bluetooth, value=on} |  |
| yes | turn on the flashlight | phone_setting(flashlight, on) | phone_setting{setting=flashlight, value=on} |  |
| yes | set the brightness to 30 percent | phone_setting(brightness, 30) | phone_setting{setting=brightness, value=30} |  |
| yes | turn the volume down | phone_setting(volume, down) | phone_setting{setting=volume, value=down} |  |
| yes | enable dark mode | phone_setting(dark_mode, on) | phone_setting{setting=dark_mode, value=on} |  |
| yes | close instagram | close_app(instagram) | close_app{name=Instagram} |  |
| yes | force stop youtube | close_app(youtube) | close_app{name=YouTube} |  |
| yes | go back | phone_button(back) | phone_button{button=back} |  |
| yes | go to the home screen | phone_button(home) | phone_button{button=home} |  |
| yes | show my notifications | phone_button(notifications) | phone_button{button=notifications} |  |
| yes | what's on my screen right now? | screen_read() | screen_read{} |  |
| yes | scroll down | screen_scroll(down) | screen_scroll{direction=down} |  |
| yes | tap the like button | screen_read() | screen_read{} |  |
| yes | add milk and eggs to groceries | list_add(grocer: milk, eggs) | list_add{items=[milk, eggs], list=Groceries} |  |
| yes | put batteries on my shopping list | list_add(shopping: batter) | list_add{items=[batteries], list=Shopping List} |  |
| yes | add call the plumber to my to-do list | list_add(to: plumber) | list_add{items=[call the plumber], list=to-do list} |  |
| yes | what's on my grocery list? | list_read(grocer) | list_read{list=Groceries} |  |
| yes | I bought the milk, tick it off groceries | list_check(milk) | list_check{item=milk, list=groceries} |  |
| yes | take a note: the spare key is under the blue pot | note_write(~key) | note_write{text=the spare key is under the blue pot} |  |
| yes | remember that my sister's birthday is on March 3 | save_fact(~march) | save_fact{fact=My sister's birthday is on March 3.} |  |
| yes | my favourite food is dosa, remember that | save_fact(~dosa) | save_fact{fact=The user's favorite food is dosa.} |  |
| yes | what did I add yesterday? | log_read(1) | log_read{days_ago=1} |  |
| **no** | what did we talk about today? | log_read(0) | reply: I don't have access to a memory of our past conversations on | I don't have access to a memory of our past conver |
| yes | what did I write about the car service? | memory_search(~car) | memory_search{query=car service} |  |
| yes | do you remember what I said about my dentist appointment? | memory_search(~dentist) | memory_search{query=dentist appointment} |  |
| yes | hi, how are you? | no tool | reply: I am doing well, thank you for asking. How can I help you to | I am doing well, thank you for asking. How can I h |
| yes | tell me a joke | no tool | reply: I can tell you a joke. Why did the scarecrow win an award? B | I can tell you a joke. Why did the scarecrow win a |
| yes | what's 12 times 8? | no tool | reply: 12 times 8 is 96. | 12 times 8 is 96. |
| yes | thanks, that's all | no tool | reply: You're welcome. Let me know if you need anything else. | You're welcome. Let me know if you need anything e |
| yes | what's your name? | no tool | reply: I am your assistant. | I am your assistant. |
| yes | I had a rough day at work | no tool | reply: I'm sorry to hear that. Would you like to tell me more about | I'm sorry to hear that. Would you like to tell me  |
| yes | what is the capital of France? | no tool | reply: The capital of France is Paris. | The capital of France is Paris. |
| yes | how do I set a timer on an iPhone? | no tool | reply: You can set a timer by opening the Clock app and then tappin | You can set a timer by opening the Clock app and t |
| yes | do you like music? | no tool | reply: I don't have personal feelings, but I can help you find musi | I don't have personal feelings, but I can help you |
| yes | what can you do? | no tool | reply: I can help you with tasks like setting timers, alarms, manag | I can help you with tasks like setting timers, ala |
