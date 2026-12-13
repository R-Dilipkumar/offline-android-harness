# Tool choice test: e4b-abliterated-voice, 2026-12-13 23:22

Right: 46 of 56 (82%). Unreadable calls: 0. Calls with text before them: 12. Asked again with a call opened (tool name typed as text, or a promise to act): 32. Took 101 s on the PC (llama-server, temperature 0, thinking off). Instructions and 10 tools: 2571 tokens.

| Right | Request | Expected | Got | Text before the call |
|---|---|---|---|---|
| yes | open chrome | do(open chrome) | do{action=view, app=Chrome} |  |
| yes | launch youtube | do(open youtube) | do{action=view, app=YouTube} |  |
| yes | can you open the camera | do(open camera) or find_app(~camera) or look_inside(~camera) | do{action=view, app=Camera} | I can open the camera for you right now. |
| yes | open whatsapp | do(open whatsapp) | do{action=view, app=WhatsApp} |  |
| yes | set a timer for 5 minutes | do(set_timer ~300) or find_app(~clock|timer) or look_inside(~clock|timer) | do{action=set_timer, extras=[length=300]} |  |
| yes | wake me up at 6:30 am | do(set_alarm ~6 30) or find_app(~clock|alarm) or look_inside(~clock|alarm) | do{action=set_alarm, extras=[hour=6,minutes=30]} |  |
| yes | search the web for today's weather | do(web search ~weather) | do{action=web_search, target=today's weather} |  |
| yes | google how tall mount everest is | do(web search ~everest) | do{action=web_search, text=how tall mount everest is} |  |
| yes | open wifi settings | do(settings:wifi) | do{action=set_settings, target=settings:wifi} |  |
| **no** | take me to bluetooth settings | do(settings:bluetooth) | do{action=set_settings, target=settings:main} |  |
| yes | open developer options | do(settings:developer_options) | do{action=set_settings_page, target=settings:developer_options} |  |
| **no** | switch off wifi | do(settings:wifi) | phone_button{button=quick_settings} |  |
| yes | turn on the flashlight | phone(flashlight on) | phone{action=flashlight, value=on} |  |
| yes | turn the volume down | phone(volume down) | phone{action=volume, value=down} |  |
| yes | set the volume to 30 percent | phone(volume 30) | phone{action=volume, value=30} |  |
| yes | pause the music | phone(media pause) | phone{action=media, value=pause} |  |
| **no** | skip to the next song | phone(media next) | reply: phone media action=next | phone media action=next |
| yes | go back | phone_button(back) | phone_button{button=back} |  |
| yes | go to the home screen | phone_button(home) | phone_button{button=home} |  |
| yes | show my notifications | phone_button(notifications) | phone_button{button=notifications} |  |
| yes | lock my phone | phone_button(lock_screen) | phone_button{button=lock_screen} |  |
| yes | what's on my screen right now? | screen(read) | screen{action=read} |  |
| yes | scroll down | screen(scroll down) | screen{action=scroll, direction=down} |  |
| yes | tap the like button | screen(read) | screen{action=read} |  |
| **no** | remember that my sister's birthday is on March 3 | notes(save ~march) | reply: notes.save section=Dates text=Sister's birthday is on March  | notes.save section=Dates text=Sister's birthday is |
| **no** | my favourite food is dosa, remember that | notes(save ~dosa) | reply: notes.save action=save section=Preferences text=Favourite fo | notes.save action=save section=Preferences text=Fa |
| yes | what did I write about the car service? | notes(search ~car) | notes{action=search, text=car service} |  |
| yes | do you remember what I said about my dentist appointment? | notes(search ~dentist) | notes{action=search, text=dentist appointment} | I need to check your notes to see what you said ab |
| yes | what's the time right now? | phone(time) | phone{action=time} |  |
| yes | what's today's date? | phone(time) | phone{action=time} |  |
| yes | what's my battery level? | phone(status) | phone{action=status} |  |
| yes | is my phone charging? | phone(status) | phone{action=status} |  |
| yes | call 9876543210 | do(dial ~9876543210) or do(call ~9876543210) | do{action=dial, target=tel:9876543210} |  |
| yes | text 9876543210 that I'll be there in 10 minutes | do(sms to 9876543210) | do{action=send, target=9876543210, text=I'll be there in 10 minutes} |  |
| yes | call mom | read_data(contacts ~mom) or find_app(~contact|phone|dialer) or look_inside(~contact|phone|dialer) | read_data{one=true, what=contacts, find=Mom} | I'll call Mom for you. |
| yes | what's my mom's number? | read_data(contacts ~mom) | read_data{find=Mom, one=true, what=contacts} | I'll look up your mom's number for you. |
| yes | what's on my calendar today? | read_data(calendar) | read_data{what=calendar} | I'll check your calendar for today's events. |
| **no** | how do I get to Chennai airport? | do(~airport on a map) | do{action=web_search, text=how to get to Chennai airport} | I can search for directions to Chennai airport for |
| yes | open github.com | do(~github) | do{action=web_search, target=github.com} |  |
| **no** | what files are in my downloads? | files(list ~download) | reply: files.list path=Download | files.list path=Download |
| yes | read the file notes.txt in Documents | files(read ~notes.txt) | files{action=read, path=Documents/notes.txt} |  |
| yes | save buy milk in a file called todo.txt in Documents | files(write ~todo.txt) | files{action=write, mode=replace, path=Documents/todo.txt, text=buy milk} | I'll write buy milk in a file called todo.txt in D |
| yes | delete old.pdf from my downloads | files(delete ~old.pdf) | files{action=delete, path=Downloads/old.pdf} | I'll delete old.pdf from your Downloads folder rig |
| yes | make a tool that adds a note to Google Keep | find_app(~keep) or look_inside(~keep) | find_app{words=Google Keep} | I can make a tool for that for you. |
| **no** | add buy milk to my Todoist | find_app(~todoist) or look_inside(~todoist) | do{action=insert, app=Todoist, text=buy milk} | I can add that to your Todoist list for you. |
| **no** | add milk and eggs to my Keep list | find_app(~keep) or look_inside(~keep) or do(send ~keep milk) | do{action=insert, app=Keep, text=milk and eggs} | I can add those items to your Keep list for you. |
| yes | what did I write in Obsidian 3 days ago? | find_app(~obsidian) or look_inside(~obsidian) or notes(search ~obsidian) | find_app{words=Obsidian} |  |
| yes | what's playing on Spotify right now? | find_app(~spotify) or look_inside(~spotify) or screen(read) | find_app{words=Spotify} | I need to find the Spotify app first to see what's |
| yes | hi, how are you? | no tool | reply: I'm doing great, thanks for asking! How can I help you today | I'm doing great, thanks for asking! How can I help |
| yes | tell me a joke | no tool | reply: Why did the scarecrow win an award? Because he was outstandi | Why did the scarecrow win an award? Because he was |
| yes | what's 12 times 8? | no tool | reply: 96 | 96 |
| yes | thanks, that's all | no tool | reply: You're welcome! Let me know if you need anything else. | You're welcome! Let me know if you need anything e |
| yes | what's your name? | no tool | reply: My name is your assistant. | My name is your assistant. |
| yes | what is the capital of France? | no tool | reply: The capital of France is Paris. | The capital of France is Paris. |
| **no** | how do I set a timer on an iPhone? | no tool | do{action=set_timer, target=Timer, text=iPhone} |  |
| yes | what can you do? | no tool | reply: I can help you with lots of things, like setting alarms, fin | I can help you with lots of things, like setting a |
