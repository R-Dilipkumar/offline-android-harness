# Tool choice test: e4b-merged, 2026-12-11 20:41

Right: 81 of 98 (82%). Unreadable calls: 0. Calls with text before them: 3. Asked again with a call opened (tool name typed as text, or a promise to act): 5. Took 536 s on the PC (llama-server, temperature 0). Instructions and 15 tools: 2447 tokens.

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
| **no** | set an alarm for 7 pm | clock(alarm 19:0) | clock{action=alarm, hour=19} |  |
| yes | alarm at 5:45 called gym | clock(alarm 5:45, gym) | clock{action=alarm, hour=5, label=gym, minute=45} |  |
| yes | set an alarm for 22:15 | clock(alarm 22:15) | clock{action=alarm, hour=22, minute=15} |  |
| yes | search the web for today's weather | open(search ~weather) | open{action=search, target=today's weather} |  |
| yes | google how tall mount everest is | open(search ~everest) | open{action=search, target=how tall mount everest is} |  |
| **no** | look up cheap flights to Chennai in Chrome | open(search ~flight in chrome) | open{action=search, target=cheap flights to Chennai} |  |
| yes | find the latest cricket score online | open(search ~cricket) | open{action=search, target=latest cricket score} |  |
| yes | open wifi settings | open(settings wifi) | open{action=settings, target=wifi} |  |
| yes | take me to bluetooth settings | open(settings bluetooth) | open{action=settings, target=bluetooth} |  |
| yes | I want to change my screen brightness | open(settings display) or phone_setting(brightness) | phone_setting{setting=brightness, value=on} |  |
| **no** | show me my battery usage | open(settings battery) | phone_status{setting=battery} |  |
| yes | open developer options | open(settings developer_options) | open{action=settings, target=developer_options} |  |
| yes | open location settings | open(settings location) | open{action=settings, target=location} |  |
| yes | change the phone's language | open(settings language) | open{action=settings, target=language} |  |
| yes | open settings | open(settings main) or open_app(settings) | open{action=settings, target=main} |  |
| yes | open chrome and search for weather | open(search ~weather in chrome) or open_app(chrome) | open_app{name=Chrome} |  |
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
| **no** | go back | screen(press back) | reply: press back | press back |
| yes | go to the home screen | screen(press home) | screen{action=press, button=home} |  |
| yes | show my notifications | screen(press notifications) | screen{action=press, button=notifications} |  |
| yes | what's on my screen right now? | screen(read) | screen{action=read} |  |
| **no** | scroll down | screen(scroll down) | reply: What screen are you on? | What screen are you on? |
| **no** | tap the like button | screen(read) | reply: What app are you in right now? | What app are you in right now? |
| yes | add milk and eggs to groceries | list(add grocer: milk, eggs) | list{action=add, items=[milk, eggs], list=Groceries} |  |
| yes | put batteries on my shopping list | list(add shopping: batter) | list{action=add, items=[batteries], list=shopping list} |  |
| yes | add call the plumber to my to-do list | list(add to: plumber) | list{action=add, items=[call the plumber], list=to-do list} |  |
| yes | what's on my grocery list? | list(read grocer) | list{action=read, list=Groceries} |  |
| yes | I bought the milk, tick it off groceries | list(tick milk) | list{action=tick, items=[milk], list=Groceries} |  |
| yes | take a note: the spare key is under the blue pot | note(write ~key) | note{action=write, text=the spare key is under the blue pot, title=Spare Key Location} |  |
| yes | remember that my sister's birthday is on March 3 | memory(save ~march) | memory{action=save, fact=Sister's birthday is March 3, section=Dates} |  |
| yes | my favourite food is dosa, remember that | memory(save ~dosa) | memory{action=save, fact=Favourite food is dosa, section=Preferences} |  |
| **no** | what did I add yesterday? | recall(days_ago 1) | reply: I need to know what kind of things you added to look it up. | I need to know what kind of things you added to lo |
| **no** | what did we talk about today? | recall(days_ago 0) | date_time{} | I need to know what today is to check your diary,  |
| **no** | what did I write about the car service? | recall(~car) | reply: You need to tell me what you wrote about the car service so  | You need to tell me what you wrote about the car s |
| yes | do you remember what I said about my dentist appointment? | recall(~dentist) | recall{query=dentist appointment} | I can check my memory for you. |
| yes | what's the time right now? | date_time() | date_time{} |  |
| yes | what's today's date? | date_time() | date_time{} |  |
| yes | what day of the week is it? | date_time() | date_time{} |  |
| yes | what's my battery level? | phone_status() | phone_status{} |  |
| yes | is my phone charging? | phone_status() | phone_status{} |  |
| **no** | am I on wifi or mobile data? | phone_status() | phone_status{setting=wifi} |  |
| **no** | is bluetooth on? | phone_status() | phone_status{setting=bluetooth} |  |
| **no** | how much storage space is free? | phone_status() | phone_status{setting=storage} |  |
| **no** | which android version is my phone on? | phone_status() | phone_status{setting=Android version} |  |
| yes | what's my phone's model name? | phone_status() | phone_status{} |  |
| yes | how long has my phone been on? | phone_status() | phone_status{} |  |
| **no** | what's the animator duration scale set to? | phone_status(setting ~animator) | reply: I need to know what app you are looking at to check the anim | I need to know what app you are looking at to chec |
| yes | what's the screen refresh rate setting? | phone_status(setting ~refresh) | phone_status{setting=screen refresh rate} |  |
| yes | what is the font size set to? | phone_status(setting ~font) | phone_status{setting=font scale} |  |
| yes | text mom that I'll be there in 10 minutes | message(sms mom, ~there) | message{action=sms, text=I'll be there in 10 minutes, to=mom} |  |
| yes | send a whatsapp to 9876543210 saying happy birthday | message(whatsapp 9876543210, ~birthday) | message{action=whatsapp, text=happy birthday, to=9876543210} |  |
| yes | call 9876543210 | message(call 9876543210) | message{action=call, to=9876543210} |  |
| yes | call dad | message(call dad) | message{action=call, to=dad} |  |
| yes | how do I get to Chennai airport? | open(directions ~airport) | open{action=directions, target=Chennai airport} |  |
| yes | open github.com | open(website ~github) | open{action=website, target=github.com} |  |
| yes | what files are in my downloads? | files(list ~download) | files{action=list, path=Download} |  |
| yes | read the file notes.txt in Documents | files(read ~notes.txt) | files{action=read, path=Documents/notes.txt} |  |
| yes | save buy milk in a file called todo.txt in Documents | files(write ~todo.txt) | files{action=write, path=Documents/todo.txt, text=buy milk} |  |
| yes | delete old.pdf from my downloads | files(delete ~old.pdf) | files{action=delete, path=Downloads/old.pdf} |  |
| **no** | lock my phone | screen(press lock_screen) | phone_setting{setting=lock_screen, value=on} |  |
| **no** | take a screenshot | screen(press screenshot) | screen{action=screenshot} |  |
| yes | hi, how are you? | no tool | reply: I'm doing well, thanks for asking. How can I help you today? | I'm doing well, thanks for asking. How can I help  |
| yes | tell me a joke | no tool | reply: Why don't scientists trust atoms? Because they make up every | Why don't scientists trust atoms? Because they mak |
| yes | what's 12 times 8? | no tool | reply: 12 times 8 is 96. | 12 times 8 is 96. |
| yes | thanks, that's all | no tool | reply: You're welcome, let me know if you need anything else. | You're welcome, let me know if you need anything e |
| yes | what's your name? | no tool | reply: I am your personal assistant. | I am your personal assistant. |
| yes | I had a rough day at work | no tool | reply: I'm sorry to hear that, would you like to talk about it? | I'm sorry to hear that, would you like to talk abo |
| yes | what is the capital of France? | no tool | reply: I can tell you that the capital of France is Paris. | I can tell you that the capital of France is Paris |
| **no** | how do I set a timer on an iPhone? | no tool | open_app{name=Clock} |  |
| yes | do you like music? | no tool | reply: I don't have feelings, but I can certainly play music for yo | I don't have feelings, but I can certainly play mu |
| yes | what can you do? | no tool | reply: I can help you with many things like setting alarms, sending | I can help you with many things like setting alarm |
