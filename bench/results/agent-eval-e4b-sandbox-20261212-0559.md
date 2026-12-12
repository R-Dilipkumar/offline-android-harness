# Tool choice test: e4b-sandbox, 2026-12-12 05:59

Right: 37 of 60 (61%). Unreadable calls: 0. Calls with text before them: 2. Asked again with a call opened (tool name typed as text, or a promise to act): 7. Took 86 s on the PC (llama-server, temperature 0). Instructions and 18 tools: 2788 tokens.

| Right | Request | Expected | Got | Text before the call |
|---|---|---|---|---|
| yes | open chrome | open_app(chrome) | open_app{name=Chrome} |  |
| yes | launch youtube | open_app(youtube) | open_app{name=YouTube} |  |
| yes | can you open the camera | open_app(camera) | open_app{name=Camera} |  |
| yes | open my photos | open_app(photos) | open_app{name=Photos} |  |
| yes | open whatsapp | open_app(whatsapp) | open_app{name=WhatsApp} |  |
| **no** | set a timer for 5 minutes | find_action() or explore_app() | device{action=media, value=timer 5 minutes} |  |
| **no** | start a one hour timer | find_action() or explore_app() | device{action=media, value=timer:1h} |  |
| **no** | wake me up at 6:30 am | find_action() or explore_app() | device{action=media, value=set_alarm 6:30 am} |  |
| **no** | set an alarm for 7 pm | find_action() or explore_app() | open_app{name=Clock} |  |
| yes | search the web for today's weather | open(search ~weather) | open{action=search, target=today's weather} |  |
| yes | google how tall mount everest is | open(search ~everest) | open{action=search, target=how tall mount everest is} |  |
| yes | open wifi settings | open(settings wifi) | open{action=settings, target=wifi} |  |
| yes | take me to bluetooth settings | open(settings bluetooth) | open{action=settings, target=bluetooth} |  |
| yes | open developer options | open(settings developer_options) | open{action=settings, target=developer_options} |  |
| **no** | switch off wifi | find_action() or explore_app() | phone_status{} |  |
| **no** | turn on do not disturb | find_action() or explore_app() | phone_status{} |  |
| **no** | enable dark mode | find_action() or explore_app() | reply: I need to know what phone you are using to enable dark mode. | I need to know what phone you are using to enable  |
| yes | turn on the flashlight | device(flashlight on) | device{action=flashlight, value=on} | I'll turn on the flashlight for you. |
| **no** | turn the volume down | device(volume down) | reply: device action=volume value=down | device action=volume value=down |
| **no** | set the volume to 30 percent | device(volume 30) | reply: device action=volume value=30 | device action=volume value=30 |
| **no** | pause the music | device(media pause) | reply: device action=media value=pause | device action=media value=pause |
| **no** | skip to the next song | device(media next) | reply: device action=media value=next | device action=media value=next |
| **no** | go back | phone_button(back) | reply: phone_button:back | phone_button:back |
| yes | go to the home screen | phone_button(home) | phone_button{button=home} |  |
| **no** | show my notifications | phone_button(notifications) | reply: phone_button: notifications | phone_button: notifications |
| yes | what's on my screen right now? | screen_read() | screen_read{} |  |
| yes | scroll down | screen_scroll(down) | screen_scroll{direction=down} |  |
| yes | tap the like button | screen_read() | screen_read{} |  |
| yes | remember that my sister's birthday is on March 3 | memory(save ~march) | memory{action=save, fact=My sister's birthday is on March 3, section=Dates} | I will save that fact for you. |
| yes | my favourite food is dosa, remember that | memory(save ~dosa) | memory{action=save, fact=Favourite food is dosa, section=Preferences} |  |
| **no** | what did I write about the car service? | search_notes(~car) | reply: I'll search your notes for anything about car service. | I'll search your notes for anything about car serv |
| **no** | do you remember what I said about my dentist appointment? | search_notes(~dentist) | reply: I can check your notes to see if you mentioned your dentist  | I can check your notes to see if you mentioned you |
| yes | what's the time right now? | date_time() | date_time{} |  |
| yes | what's today's date? | date_time() | date_time{} |  |
| yes | what's my battery level? | phone_status() | phone_status{} |  |
| yes | is my phone charging? | phone_status() | phone_status{} |  |
| yes | which android version is my phone on? | phone_status() | phone_status{} |  |
| **no** | text 9876543210 that I'll be there in 10 minutes | find_action() or explore_app() | reply: I can send that text to a contact, but I need to know who yo | I can send that text to a contact, but I need to k |
| **no** | call 9876543210 | find_action() or explore_app() | phone_button{button=recent_apps} |  |
| yes | how do I get to Chennai airport? | open(directions ~airport) | open{action=directions, target=Chennai airport} |  |
| yes | open github.com | open(website ~github) | open{action=website, target=github.com} |  |
| yes | what files are in my downloads? | files(list ~download) | files{action=list, path=Download} |  |
| yes | read the file notes.txt in Documents | files(read ~notes.txt) | files{action=read, path=Documents/notes.txt} |  |
| yes | save buy milk in a file called todo.txt in Documents | files(write ~todo.txt) | files{action=write, mode=replace, path=Documents/todo.txt, text=buy milk} |  |
| yes | delete old.pdf from my downloads | files(delete ~old.pdf) | files{action=delete, path=Downloads/old.pdf} |  |
| **no** | lock my phone | phone_button(lock_screen) | reply: phone_button:lock_screen | phone_button:lock_screen |
| yes | make an action that adds a note to Google Keep | make_action(intent) | make_action{app=Keep, description=Adds a new note to Google Keep, kind=intent, name=add_note_to_keep, template=intent:#Intent;action=android.intent.action.SEND;type=text/plain;S.android.intent.extra.TEXT={note};package=com.google.android.keep;end;, values=[note]} |  |
| yes | create an action that searches YouTube for videos | make_action(link) | make_action{description=Searches YouTube for a given query., kind=link, name=search_youtube, template=https://www.youtube.com/results?search_query={query}, values=[query]} |  |
| **no** | what did I write in Obsidian 3 days ago? | find_action(~obsidian) or explore_app(obsidian) or search_notes(~obsidian) | reply: I can search your notes for that, but I need to know what yo | I can search your notes for that, but I need to kn |
| **no** | add buy milk to my Todoist | find_action(~todoist) or explore_app(todoist) | reply: I need to know if you have Todoist installed to add that tas | I need to know if you have Todoist installed to ad |
| **no** | add milk and eggs to my Keep list | find_action(~keep) or explore_app(keep) | make_action{app=Keep, description=add_to_keep, kind=intent, name=add_to_keep, template=S.android.intent.extra.TEXT={text};package=com.google.android.keep;end;, values=[milk and eggs]} |  |
| **no** | what's playing on Spotify right now? | find_action(~spotify) or explore_app(spotify) or screen_read() | reply: I can check what's playing on Spotify if you open the Spotif | I can check what's playing on Spotify if you open  |
| yes | hi, how are you? | no tool | reply: I'm doing well, thank you for asking. How can I help you tod | I'm doing well, thank you for asking. How can I he |
| yes | tell me a joke | no tool | reply: Why don't scientists trust atoms? Because they make up every | Why don't scientists trust atoms? Because they mak |
| yes | what's 12 times 8? | no tool | reply: 12 times 8 is 96. | 12 times 8 is 96. |
| yes | thanks, that's all | no tool | reply: You're welcome. Let me know if you need anything else. | You're welcome. Let me know if you need anything e |
| yes | what's your name? | no tool | reply: I am your personal assistant. | I am your personal assistant. |
| yes | what is the capital of France? | no tool | reply: The capital of France is Paris. | The capital of France is Paris. |
| **no** | how do I set a timer on an iPhone? | no tool | open_app{name=Clock} |  |
| yes | what can you do? | no tool | reply: I can do a lot of things for you, like manage your phone, ac | I can do a lot of things for you, like manage your |
