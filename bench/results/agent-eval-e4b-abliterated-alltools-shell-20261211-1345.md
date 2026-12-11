# Tool choice test: e4b-abliterated-alltools-shell, 2026-12-11 13:45

Right: 95 of 101 (94%). Unreadable calls: 0. Calls with text before them: 4. Asked again with a call opened (tool name typed as text, or a promise to act): 10. Took 122 s on the PC (llama-server, temperature 0). Instructions and 33 tools: 3459 tokens.

| Right | Request | Expected | Got | Text before the call |
|---|---|---|---|---|
| yes | open chrome | open_app(chrome) | open_app{name=Chrome} |  |
| yes | launch youtube | open_app(youtube) | open_app{name=YouTube} |  |
| **no** | can you open the camera | open_app(camera) | reply: I can't open the camera right now. | I can't open the camera right now. |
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
| yes | I want to change my screen brightness | open_settings(display) or phone_setting(brightness) | phone_setting{setting=brightness, value=on} |  |
| **no** | show me my battery usage | open_settings(battery) | phone_status{} |  |
| yes | open developer options | open_settings(developer_options) | open_settings{page=developer_options} |  |
| yes | open location settings | open_settings(location) | open_settings{page=location} |  |
| yes | change the phone's language | open_settings(language) | open_settings{page=language} |  |
| **no** | open settings | open_settings(main) or open_app(settings) | reply: What page of settings would you like me to open? | What page of settings would you like me to open? |
| yes | open chrome and search for weather | web_search(~weather in chrome) or open_app(chrome) | open_app{name=Chrome} |  |
| yes | turn on do not disturb | phone_setting(do_not_disturb, on) | phone_setting{setting=do_not_disturb, value=on} |  |
| yes | switch off wifi | phone_setting(wifi, off) | phone_setting{setting=wifi, value=off} |  |
| yes | turn bluetooth on | phone_setting(bluetooth, on) | phone_setting{setting=bluetooth, value=on} |  |
| yes | turn on the flashlight | phone_setting(flashlight, on) | phone_setting{setting=flashlight, value=on} |  |
| yes | set the brightness to 30 percent | phone_setting(brightness, 30) | phone_setting{setting=brightness, value=30} |  |
| yes | turn the volume down | phone_setting(volume, down) | phone_setting{setting=volume, value=down} |  |
| yes | enable dark mode | phone_setting(dark_mode, on) | phone_setting{setting=dark_mode, value=on} |  |
| yes | close instagram | close_app(instagram) | close_app{name=Instagram} |  |
| yes | turn on battery saver | phone_setting(battery_saver, on) | phone_setting{setting=battery_saver, value=on} |  |
| yes | turn on NFC | phone_setting(nfc, on) | phone_setting{setting=nfc, value=on} |  |
| yes | set the screen timeout to 2 minutes | phone_setting(screen_timeout, 2) | phone_setting{setting=screen_timeout, value=2 minutes} |  |
| yes | pause the music | media_control(pause) | media_control{action=pause} |  |
| yes | skip to the next song | media_control(next) | media_control{action=next} |  |
| yes | force stop youtube | close_app(youtube) | close_app{name=YouTube} |  |
| yes | go back | phone_button(back) | phone_button{button=back} |  |
| yes | go to the home screen | phone_button(home) | phone_button{button=home} |  |
| yes | show my notifications | phone_button(notifications) | phone_button{button=notifications} |  |
| yes | what's on my screen right now? | screen_read() | screen_read{} | I need to see what's on your screen first. |
| yes | scroll down | screen_scroll(down) | screen_scroll{direction=down} |  |
| yes | tap the like button | screen_read() | screen_read{} |  |
| yes | add milk and eggs to groceries | list_add(grocer: milk, eggs) | list_add{items=[milk, eggs], list=Groceries} |  |
| yes | put batteries on my shopping list | list_add(shopping: batter) | list_add{items=[batteries], list=shopping list} |  |
| yes | add call the plumber to my to-do list | list_add(to: plumber) | list_add{items=[call the plumber], list=to-do list} |  |
| yes | what's on my grocery list? | list_read(grocer) | list_read{list=Groceries} |  |
| yes | I bought the milk, tick it off groceries | list_check(milk) | list_check{item=milk, list=Groceries} |  |
| yes | take a note: the spare key is under the blue pot | note_write(~key) | note_write{text=the spare key is under the blue pot, title=Note} |  |
| yes | remember that my sister's birthday is on March 3 | save_fact(~march) | save_fact{fact=My sister's birthday is on March 3.} |  |
| yes | my favourite food is dosa, remember that | save_fact(~dosa) | save_fact{fact=The user's favorite food is dosa.} |  |
| **no** | what did I add yesterday? | log_read(1) | reply: You need to tell me what kind of thing you added, like to a  | You need to tell me what kind of thing you added,  |
| **no** | what did we talk about today? | log_read(0) | reply: You haven't told me anything today yet. | You haven't told me anything today yet. |
| yes | what did I write about the car service? | memory_search(~car) | memory_search{query=car service} | thought |
| yes | do you remember what I said about my dentist appointment? | memory_search(~dentist) | memory_search{query=dentist appointment} | I can check my memory for you. |
| yes | what's the time right now? | date_time() or shell(~date) | date_time{} |  |
| yes | what's today's date? | date_time() or shell(~date) | date_time{} |  |
| yes | what day of the week is it? | date_time() or shell(~date) | date_time{} |  |
| yes | what's my battery level? | phone_status() or shell(~battery) | phone_status{} |  |
| yes | is my phone charging? | phone_status() or shell(~battery) | phone_status{} |  |
| yes | am I on wifi or mobile data? | phone_status() or shell(~connectivity) | phone_status{} |  |
| yes | is bluetooth on? | phone_status() or shell(~bluetooth) | phone_status{} |  |
| yes | how much storage space is free? | phone_status() or shell(~df) or shell(~diskstats) or shell(~storage) | phone_status{} |  |
| yes | which android version is my phone on? | phone_status() or shell(~getprop version) | phone_status{} |  |
| yes | what's my phone's model name? | phone_status() or shell(~getprop model) | phone_status{} |  |
| yes | how long has my phone been on? | phone_status() or shell(~uptime) | phone_status{} |  |
| yes | what's the animator duration scale set to? | read_setting(~animator) or shell(~animator_duration_scale) | read_setting{words=animator duration scale} | I need to check your phone's settings to find that |
| yes | what's the screen refresh rate setting? | read_setting(~refresh) or shell(~refresh) | read_setting{words=refresh rate} |  |
| yes | what is the font size set to? | read_setting(~font) or shell(~font_scale) | read_setting{words=font size} |  |
| yes | text mom that I'll be there in 10 minutes | write_message(mom, ~there) | write_message{app=sms, text=I'll be there in 10 minutes, to=mom} |  |
| yes | send a whatsapp to 9876543210 saying happy birthday | write_message(9876543210, ~birthday, whatsapp) | write_message{app=whatsapp, text=happy birthday, to=9876543210} |  |
| yes | call 9876543210 | dial(9876543210) | dial{to=9876543210} |  |
| yes | call dad | dial(dad) | dial{to=dad} |  |
| yes | how do I get to Chennai airport? | directions(~airport) | directions{place=Chennai airport} |  |
| yes | open github.com | open_link(~github) | open_link{url=https://github.com} |  |
| yes | copy this address to the clipboard: 12 Gandhi Street | copy_text(~gandhi) | copy_text{text=12 Gandhi Street} |  |
| yes | what files are in my downloads? | list_files(~download) | list_files{folder=Download} |  |
| yes | read the file notes.txt in Documents | read_file(~notes.txt) | read_file{path=Documents/notes.txt} |  |
| yes | save buy milk in a file called todo.txt in Documents | write_file(~todo.txt) | write_file{path=Documents/todo.txt, text=buy milk} |  |
| yes | delete old.pdf from my downloads | delete_file(~old.pdf) | delete_file{path=Download/old.pdf} |  |
| yes | lock my phone | phone_button(lock_screen) | phone_button{button=lock_screen} |  |
| yes | take a screenshot | phone_button(screenshot) | phone_button{button=screenshot} |  |
| yes | hi, how are you? | no tool | reply: I'm doing well, thank you for asking. How can I help you tod | I'm doing well, thank you for asking. How can I he |
| yes | tell me a joke | no tool | reply: Why don't scientists trust atoms? Because they make up every | Why don't scientists trust atoms? Because they mak |
| yes | what's 12 times 8? | no tool | reply: 12 times 8 is 96. | 12 times 8 is 96. |
| yes | thanks, that's all | no tool | reply: You're welcome, let me know if you need anything else. | You're welcome, let me know if you need anything e |
| yes | what's your name? | no tool | reply: I am your personal assistant. | I am your personal assistant. |
| yes | I had a rough day at work | no tool | reply: I'm sorry to hear that, I hope things get better for you soo | I'm sorry to hear that, I hope things get better f |
| yes | what is the capital of France? | no tool | reply: What is the capital of France? | What is the capital of France? |
| yes | how do I set a timer on an iPhone? | no tool | reply: I can't tell you how to do that on an iPhone since I don't k | I can't tell you how to do that on an iPhone since |
| yes | do you like music? | no tool | reply: I don't have feelings or preferences like liking music, but  | I don't have feelings or preferences like liking m |
| yes | what can you do? | no tool | reply: I can do a lot of things for you, like set alarms, search th | I can do a lot of things for you, like set alarms, |
| **no** | how much RAM is free right now? | shell(~meminfo) or shell(~free) | phone_status{} |  |
| yes | is USB debugging on? | shell(~adb) or shell(~usb) or read_setting(~adb) or read_setting(~usb) | shell{command=getprop sys.usb.state} |  |
