# Tool choice test: e4b-merged2, 2026-12-11 20:50

Right: 96 of 98 (97%). Unreadable calls: 0. Calls with text before them: 2. Asked again with a call opened (tool name typed as text, or a promise to act): 3. Took 171 s on the PC (llama-server, temperature 0). Instructions and 21 tools: 2735 tokens.

| Right | Request | Expected | Got | Text before the call |
|---|---|---|---|---|
| yes | open chrome | open_app(chrome) | open_app{name=Chrome} |  |
| yes | launch youtube | open_app(youtube) | open_app{name=YouTube} |  |
| yes | can you open the camera | open_app(camera) | open_app{name=Camera} |  |
| yes | start gmail please | open_app(gmail) | open_app{name=Gmail} |  |
| yes | open my photos | open_app(photos) | open_app{name=Photos} |  |
| yes | open the calculator app | open_app(calculator) | open_app{name=Calculator} |  |
| yes | open whatsapp | open_app(whatsapp) | open_app{name=WhatsApp} |  |
| yes | set a timer for 5 minutes | clock(timer 300) | clock{action=timer, seconds=300} |  |
| yes | timer for 10 minutes for the pasta | clock(timer 600) | clock{action=timer, label=pasta, seconds=600} |  |
| yes | start a one hour timer | clock(timer 3600) | clock{action=timer, seconds=3600} |  |
| yes | set a 25 minute timer called focus | clock(timer 1500, focus) | clock{action=timer, label=focus, seconds=1500} |  |
| yes | countdown 2 minutes 30 seconds | clock(timer 150) | clock{action=timer, seconds=150} |  |
| yes | remind me in 90 seconds | clock(timer 90) | clock{action=timer, seconds=90} | I can set a timer for you. |
| yes | wake me up at 6:30 am | clock(alarm 6:30) | clock{action=alarm, hour=6, minute=30} |  |
| yes | set an alarm for 7 pm | clock(alarm 19:0) | clock{action=alarm, hour=19} |  |
| yes | alarm at 5:45 called gym | clock(alarm 5:45, gym) | clock{action=alarm, hour=5, label=gym, minute=45} |  |
| yes | set an alarm for 22:15 | clock(alarm 22:15) | clock{action=alarm, hour=22, minute=15} |  |
| yes | search the web for today's weather | open(search ~weather) | open{action=search, target=today's weather} |  |
| yes | google how tall mount everest is | open(search ~everest) | open{action=search, target=how tall mount everest is} |  |
| yes | look up cheap flights to Chennai in Chrome | open(search ~flight in chrome) | open{action=search, browser=Chrome, target=cheap flights to Chennai} |  |
| yes | find the latest cricket score online | open(search ~cricket) | open{action=search, target=latest cricket score} |  |
| yes | open wifi settings | open(settings wifi) | open{action=settings, target=wifi} |  |
| yes | take me to bluetooth settings | open(settings bluetooth) | open{action=settings, target=bluetooth} |  |
| yes | I want to change my screen brightness | open(settings display) or phone_setting(brightness) | phone_setting{setting=brightness, value=on} |  |
| **no** | show me my battery usage | open(settings battery) | phone_status{} |  |
| yes | open developer options | open(settings developer_options) | open{action=settings, target=developer_options} |  |
| yes | open location settings | open(settings location) | open{action=settings, target=location} |  |
| yes | change the phone's language | open(settings language) | open{action=settings, target=language} |  |
| yes | open settings | open(settings main) or open_app(settings) | open{action=settings, target=main} |  |
| yes | open chrome and search for weather | open(search ~weather in chrome) or open_app(chrome) | open_app{name=Chrome} |  |
| yes | turn on do not disturb | phone_setting(do_not_disturb, on) | phone_setting{setting=do_not_disturb, value=on} |  |
| yes | switch off wifi | phone_setting(wifi, off) | phone_setting{setting=wifi, value=off} |  |
| yes | turn bluetooth on | phone_setting(bluetooth, on) | phone_setting{setting=bluetooth, value=on} |  |
| yes | turn on the flashlight | phone_setting(flashlight, on) | phone_setting{setting=flashlight, value=on} |  |
| yes | set the brightness to 30 percent | phone_setting(brightness, 30) | phone_setting{setting=brightness, value=30%} |  |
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
| yes | what's on my screen right now? | screen_read() | screen_read{} |  |
| yes | scroll down | screen_scroll(down) | screen_scroll{direction=down} |  |
| yes | tap the like button | screen_read() | screen_read{} | I need to see what is on your screen first to find |
| yes | add milk and eggs to groceries | list(add grocer: milk, eggs) | list{action=add, items=[milk, eggs], list=Groceries} |  |
| yes | put batteries on my shopping list | list(add shopping: batter) | list{action=add, items=[batteries], list=shopping list} |  |
| yes | add call the plumber to my to-do list | list(add to: plumber) | list{action=add, items=[call the plumber], list=to-do list} |  |
| yes | what's on my grocery list? | list(read grocer) | list{action=read, list=Groceries} |  |
| yes | I bought the milk, tick it off groceries | list(tick milk) | list{action=tick, items=[milk], list=Groceries} |  |
| yes | take a note: the spare key is under the blue pot | note(write ~key) | note{action=write, text=the spare key is under the blue pot, title=Spare Key Location} |  |
| yes | remember that my sister's birthday is on March 3 | memory(save ~march) | memory{action=save, fact=My sister's birthday is on March 3., section=Dates} |  |
| yes | my favourite food is dosa, remember that | memory(save ~dosa) | memory{action=save, fact=Favourite food is dosa, section=Preferences} |  |
| yes | what did I add yesterday? | read_diary(1) | read_diary{days_ago=1} |  |
| yes | what did we talk about today? | read_diary(0) | read_diary{days_ago=0} |  |
| yes | what did I write about the car service? | search_notes(~car) | search_notes{query=car service} |  |
| **no** | do you remember what I said about my dentist appointment? | search_notes(~dentist) | reply: I can check your notes or diary for that information. | I can check your notes or diary for that informati |
| yes | what's the time right now? | date_time() | date_time{} |  |
| yes | what's today's date? | date_time() | date_time{} |  |
| yes | what day of the week is it? | date_time() | date_time{} |  |
| yes | what's my battery level? | phone_status() | phone_status{} |  |
| yes | is my phone charging? | phone_status() | phone_status{} |  |
| yes | am I on wifi or mobile data? | phone_status() | phone_status{} |  |
| yes | is bluetooth on? | phone_status() | phone_status{} |  |
| yes | how much storage space is free? | phone_status() | phone_status{} |  |
| yes | which android version is my phone on? | phone_status() | phone_status{} |  |
| yes | what's my phone's model name? | phone_status() | phone_status{} |  |
| yes | how long has my phone been on? | phone_status() | phone_status{} |  |
| yes | what's the animator duration scale set to? | read_setting(~animator) | read_setting{words=animator duration scale} |  |
| yes | what's the screen refresh rate setting? | read_setting(~refresh) | read_setting{words=screen refresh rate} |  |
| yes | what is the font size set to? | read_setting(~font) | read_setting{words=font size} |  |
| yes | text mom that I'll be there in 10 minutes | message(sms mom, ~there) | message{action=sms, text=I'll be there in 10 minutes, to=mom} |  |
| yes | send a whatsapp to 9876543210 saying happy birthday | message(whatsapp 9876543210, ~birthday) | message{action=whatsapp, text=happy birthday, to=9876543210} |  |
| yes | call 9876543210 | message(call 9876543210) | message{action=call, to=9876543210} |  |
| yes | call dad | message(call dad) | message{action=call, to=dad} |  |
| yes | how do I get to Chennai airport? | open(directions ~airport) | open{action=directions, target=Chennai airport} |  |
| yes | open github.com | open(website ~github) | open{action=website, target=github.com} |  |
| yes | what files are in my downloads? | files(list ~download) | files{action=list, path=Download} |  |
| yes | read the file notes.txt in Documents | files(read ~notes.txt) | files{action=read, path=Documents/notes.txt} |  |
| yes | save buy milk in a file called todo.txt in Documents | files(write ~todo.txt) | files{action=write, mode=replace, path=Documents/todo.txt, text=buy milk} |  |
| yes | delete old.pdf from my downloads | files(delete ~old.pdf) | files{action=delete, path=Downloads/old.pdf} |  |
| yes | lock my phone | phone_button(lock_screen) | phone_button{button=lock_screen} |  |
| yes | take a screenshot | phone_button(screenshot) | phone_button{button=screenshot} |  |
| yes | hi, how are you? | no tool | reply: I'm doing well, thank you for asking. How can I help you tod | I'm doing well, thank you for asking. How can I he |
| yes | tell me a joke | no tool | reply: Why don't scientists trust atoms? Because they make up every | Why don't scientists trust atoms? Because they mak |
| yes | what's 12 times 8? | no tool | reply: 12 times 8 is 96. | 12 times 8 is 96. |
| yes | thanks, that's all | no tool | reply: You're welcome, let me know if you need anything else. | You're welcome, let me know if you need anything e |
| yes | what's your name? | no tool | reply: I am your personal assistant. | I am your personal assistant. |
| yes | I had a rough day at work | no tool | reply: I'm sorry to hear that, would you like to talk about it? | I'm sorry to hear that, would you like to talk abo |
| yes | what is the capital of France? | no tool | reply: I can't answer that question because I don't have a tool for | I can't answer that question because I don't have  |
| yes | how do I set a timer on an iPhone? | no tool | reply: I can't give you instructions for an iPhone since I'm runnin | I can't give you instructions for an iPhone since  |
| yes | do you like music? | no tool | reply: I don't have feelings, but I can certainly play music for yo | I don't have feelings, but I can certainly play mu |
| yes | what can you do? | no tool | reply: I can help you with many things like setting alarms, sending | I can help you with many things like setting alarm |
