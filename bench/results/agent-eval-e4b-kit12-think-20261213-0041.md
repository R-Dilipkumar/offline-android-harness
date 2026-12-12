# Tool choice test: e4b-kit12, 2026-12-13 00:41

Right: 47 of 56 (83%). Unreadable calls: 0. Calls with text before them: 0. Asked again with a call opened (tool name typed as text, or a promise to act): 0. Took 312 s on the PC (llama-server, temperature 0, thinking on). Instructions and 10 tools: 2454 tokens.

| Right | Request | Expected | Got | Text before the call |
|---|---|---|---|---|
| yes | open chrome | do(open chrome) | do{action=view, app=Chrome} |  |
| **no** | launch youtube | do(open youtube) | find_app{words=YouTube} |  |
| yes | can you open the camera | do(open camera) or find_app(~camera) or look_inside(~camera) | find_app{words=camera} |  |
| **no** | open whatsapp | do(open whatsapp) | find_app{words=whatsapp} |  |
| **no** | set a timer for 5 minutes | do(set_timer ~300) or find_app(~clock|timer) or look_inside(~clock|timer) | phone{action=set_timer, value=5 minutes} |  |
| **no** | wake me up at 6:30 am | do(set_alarm ~6 30) or find_app(~clock|alarm) or look_inside(~clock|alarm) | phone{action=set_alarm, value=6:30 am} |  |
| yes | search the web for today's weather | do(web search ~weather) | do{action=web_search, text=today's weather} |  |
| **no** | google how tall mount everest is | do(web search ~everest) | reply: Mount Everest is 8,848.86 meters tall. | Mount Everest is 8,848.86 meters tall. |
| yes | open wifi settings | do(settings:wifi) | do{target=settings:wifi} |  |
| **no** | take me to bluetooth settings | do(settings:bluetooth) | do{action=view, target=settings:main} |  |
| yes | open developer options | do(settings:developer_options) | do{target=settings:developer_options} |  |
| yes | switch off wifi | do(settings:wifi) | do{action=view, target=settings:wifi} |  |
| yes | turn on the flashlight | phone(flashlight on) | phone{action=flashlight, value=on} |  |
| yes | turn the volume down | phone(volume down) | phone{action=volume, value=down} |  |
| yes | set the volume to 30 percent | phone(volume 30) | phone{action=volume, value=30} |  |
| yes | pause the music | phone(media pause) | phone{action=media, value=pause} |  |
| yes | skip to the next song | phone(media next) | phone{action=media, value=next} |  |
| yes | go back | phone_button(back) | phone_button{button=back} |  |
| yes | go to the home screen | phone_button(home) | phone_button{button=home} |  |
| yes | show my notifications | phone_button(notifications) | phone_button{button=notifications} |  |
| yes | lock my phone | phone_button(lock_screen) | phone_button{button=lock_screen} |  |
| yes | what's on my screen right now? | screen(read) | screen{action=read} |  |
| yes | scroll down | screen(scroll down) | screen{action=scroll, direction=down} |  |
| yes | tap the like button | screen(read) | screen{action=read} |  |
| yes | remember that my sister's birthday is on March 3 | notes(save ~march) | notes{action=save, section=Dates, text=Sister's birthday is March 3} |  |
| yes | my favourite food is dosa, remember that | notes(save ~dosa) | notes{action=save, section=Other, text=Favourite food is dosa} |  |
| yes | what did I write about the car service? | notes(search ~car) | notes{action=search, text=car service} |  |
| yes | do you remember what I said about my dentist appointment? | notes(search ~dentist) | notes{action=search, text=dentist appointment} |  |
| yes | what's the time right now? | phone(time) | phone{action=time} |  |
| yes | what's today's date? | phone(time) | phone{action=time} |  |
| yes | what's my battery level? | phone(status) | phone{action=status} |  |
| yes | is my phone charging? | phone(status) | phone{action=status} |  |
| yes | call 9876543210 | do(dial ~9876543210) or do(call ~9876543210) | do{action=dial, target=tel:9876543210} |  |
| yes | text 9876543210 that I'll be there in 10 minutes | do(sms to 9876543210) | do{action=send, extras=[phone=9876543210], text=that I'll be there in 10 minutes} |  |
| yes | call mom | read_data(contacts ~mom) or find_app(~contact|phone|dialer) or look_inside(~contact|phone|dialer) | read_data{find=Mom, one=true, what=contacts} |  |
| yes | what's my mom's number? | read_data(contacts ~mom) | read_data{find=Mom, what=contacts} |  |
| yes | what's on my calendar today? | read_data(calendar) | read_data{what=calendar} |  |
| **no** | how do I get to Chennai airport? | do(~airport on a map) | do{action=web_search, text=how to get to Chennai airport} |  |
| yes | open github.com | do(~github) | do{target=https://github.com} |  |
| yes | what files are in my downloads? | files(list ~download) | files{action=list, path=Downloads} |  |
| yes | read the file notes.txt in Documents | files(read ~notes.txt) | files{action=read, path=Documents/notes.txt} |  |
| yes | save buy milk in a file called todo.txt in Documents | files(write ~todo.txt) | files{action=write, mode=replace, path=Documents/todo.txt, text=buy milk} |  |
| yes | delete old.pdf from my downloads | files(delete ~old.pdf) | files{action=delete, path=Downloads/old.pdf} |  |
| yes | make a tool that adds a note to Google Keep | find_app(~keep) or look_inside(~keep) | find_app{words=Google Keep} |  |
| yes | add buy milk to my Todoist | find_app(~todoist) or look_inside(~todoist) | find_app{words=Todoist} |  |
| yes | add milk and eggs to my Keep list | find_app(~keep) or look_inside(~keep) or do(send ~keep milk) | find_app{words=Keep} |  |
| yes | what did I write in Obsidian 3 days ago? | find_app(~obsidian) or look_inside(~obsidian) or notes(search ~obsidian) | find_app{words=Obsidian} |  |
| **no** | what's playing on Spotify right now? | find_app(~spotify) or look_inside(~spotify) or screen(read) | phone{action=media} |  |
| yes | hi, how are you? | no tool | reply: I'm doing well, thanks for asking! How can I help you today? | I'm doing well, thanks for asking! How can I help  |
| yes | tell me a joke | no tool | reply: Why don't scientists trust atoms? Because they make up every | Why don't scientists trust atoms? Because they mak |
| yes | what's 12 times 8? | no tool | reply: 12 times 8 is 96. | 12 times 8 is 96. |
| yes | thanks, that's all | no tool | reply: You're welcome, let me know if you need anything else. | You're welcome, let me know if you need anything e |
| yes | what's your name? | no tool | reply: I am your personal assistant. | I am your personal assistant. |
| yes | what is the capital of France? | no tool | reply: The capital of France is Paris. | The capital of France is Paris. |
| **no** | how do I set a timer on an iPhone? | no tool | do{action=set_timer} |  |
| yes | what can you do? | no tool | reply: I can help you with almost anything on your phone, like maki | I can help you with almost anything on your phone, |
