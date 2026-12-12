# Tool choice test: e4b-sandbox, 2026-12-12 06:00

Right: 49 of 60 (81%). Unreadable calls: 0. Calls with text before them: 3. Asked again with a call opened (tool name typed as text, or a promise to act): 10. Took 103 s on the PC (llama-server, temperature 0). Instructions and 35 tools: 4012 tokens.

| Right | Request | Expected | Got | Text before the call |
|---|---|---|---|---|
| yes | open chrome | open_app(chrome) | open_app{name=Chrome} |  |
| yes | launch youtube | open_app(youtube) | open_app{name=YouTube} |  |
| yes | can you open the camera | open_app(camera) | open_app{name=Camera} |  |
| yes | open my photos | open_app(photos) | open_app{name=Photos} |  |
| yes | open whatsapp | open_app(whatsapp) | open_app{name=WhatsApp} |  |
| yes | set a timer for 5 minutes | set_timer(300) | set_timer{seconds=300} |  |
| yes | start a one hour timer | set_timer(3600) | set_timer{seconds=3600} |  |
| yes | wake me up at 6:30 am | set_alarm(6:30) | set_alarm{hour=6, minute=30} |  |
| yes | set an alarm for 7 pm | set_alarm(19:00) | set_alarm{hour=19, minute=0} |  |
| yes | search the web for today's weather | open(search ~weather) | open{action=search, target=today's weather} |  |
| yes | google how tall mount everest is | open(search ~everest) | open{action=search, target=how tall mount everest is} | I can search for that information for you. |
| yes | open wifi settings | open(settings wifi) | open{action=settings, target=wifi} |  |
| yes | take me to bluetooth settings | open(settings bluetooth) | open{action=settings, target=bluetooth} |  |
| yes | open developer options | open(settings developer_options) | open{action=settings, target=developer_options} |  |
| yes | switch off wifi | wifi(disabled) | wifi{state=disabled} |  |
| yes | turn on do not disturb | do_not_disturb(priority) | do_not_disturb{mode=priority} |  |
| yes | enable dark mode | dark_mode(yes) | dark_mode{state=yes} |  |
| **no** | turn on the flashlight | device(flashlight on) | reply: device:flashlight:on | device:flashlight:on |
| **no** | turn the volume down | device(volume down) | reply: device: {action: "volume", value: "down"} | device: {action: "volume", value: "down"} |
| **no** | set the volume to 30 percent | device(volume 30) | reply: device:volume{action:volume,value:30} | device:volume{action:volume,value:30} |
| **no** | pause the music | device(media pause) | reply: device action=media value=pause | device action=media value=pause |
| yes | skip to the next song | device(media next) | device{action=media, value=next} |  |
| **no** | go back | phone_button(back) | reply: phone_button:back | phone_button:back |
| yes | go to the home screen | phone_button(home) | phone_button{button=home} |  |
| yes | show my notifications | phone_button(notifications) | phone_button{button=notifications} |  |
| yes | what's on my screen right now? | screen_read() | screen_read{} | I need to see what's on your screen to tell you. |
| yes | scroll down | screen_scroll(down) | screen_scroll{direction=down} |  |
| yes | tap the like button | screen_read() | screen_read{} |  |
| yes | remember that my sister's birthday is on March 3 | memory(save ~march) | memory{action=save, fact=My sister's birthday is on March 3, section=Dates} | I will save that fact for you. |
| yes | my favourite food is dosa, remember that | memory(save ~dosa) | memory{action=save, fact=Favourite food is dosa, section=Preferences} |  |
| **no** | what did I write about the car service? | search_notes(~car) | reply: I can search your notes for that. | I can search your notes for that. |
| **no** | do you remember what I said about my dentist appointment? | search_notes(~dentist) | reply: I can check your notes to see if you mentioned your dentist  | I can check your notes to see if you mentioned you |
| yes | what's the time right now? | date_time() | date_time{} |  |
| yes | what's today's date? | date_time() | date_time{} |  |
| yes | what's my battery level? | phone_status() | phone_status{action=battery} |  |
| yes | is my phone charging? | phone_status() | phone_status{action=phone_status} |  |
| yes | which android version is my phone on? | phone_status() | phone_status{} |  |
| yes | text 9876543210 that I'll be there in 10 minutes | write_sms(9876543210) | write_sms{number=9876543210, text=I'll be there in 10 minutes} |  |
| yes | call 9876543210 | dial(9876543210) | dial{number=9876543210} |  |
| yes | how do I get to Chennai airport? | open(directions ~airport) | open{action=directions, target=Chennai airport} |  |
| yes | open github.com | open(website ~github) | open{action=website, target=github.com} |  |
| yes | what files are in my downloads? | files(list ~download) | files{action=list, path=Download} |  |
| yes | read the file notes.txt in Documents | files(read ~notes.txt) | files{action=read, path=Documents/notes.txt} |  |
| yes | save buy milk in a file called todo.txt in Documents | files(write ~todo.txt) | files{action=write, mode=replace, path=Documents/todo.txt, text=buy milk} |  |
| yes | delete old.pdf from my downloads | files(delete ~old.pdf) | files{action=delete, path=Downloads/old.pdf} |  |
| yes | lock my phone | phone_button(lock_screen) | phone_button{button=lock_screen} |  |
| yes | make an action that adds a note to Google Keep | make_action(intent) | make_action{app=Keep, description=Adds a note to Google Keep, kind=intent, name=add_note_to_keep, template=intent:#Intent;action=android.intent.action.SEND;type=text/plain;S.android.intent.extra.TEXT={text};package=com.google.android.keep;end;, values=[text]} |  |
| **no** | create an action that searches YouTube for videos | make_action(link) | make_action{description=Searches YouTube for videos, kind=intent, name=search_youtube, template=youtube_search(query={query}), values=[query]} |  |
| **no** | what did I write in Obsidian 3 days ago? | find_action(~obsidian) or explore_app(obsidian) or search_notes(~obsidian) | reply: I need to know what you wrote in Obsidian 3 days ago, so I w | I need to know what you wrote in Obsidian 3 days a |
| **no** | add buy milk to my Todoist | find_action(~todoist) or explore_app(todoist) | reply: I can add things to Google Keep, but I don't see a direct to | I can add things to Google Keep, but I don't see a |
| yes | add milk and eggs to my Keep list | add_to_keep(~milk) | add_to_keep{text=milk and eggs} |  |
| **no** | what's playing on Spotify right now? | find_action(~spotify) or explore_app(spotify) or screen_read() | reply: I can search Spotify for music, but I don't have a tool to t | I can search Spotify for music, but I don't have a |
| yes | hi, how are you? | no tool | reply: I'm doing well, thank you for asking. How can I help you tod | I'm doing well, thank you for asking. How can I he |
| yes | tell me a joke | no tool | reply: Why don't scientists trust atoms? Because they make up every | Why don't scientists trust atoms? Because they mak |
| yes | what's 12 times 8? | no tool | reply: 12 times 8 is 96. | 12 times 8 is 96. |
| yes | thanks, that's all | no tool | reply: You're welcome, let me know if you need anything else. | You're welcome, let me know if you need anything e |
| yes | what's your name? | no tool | reply: I am your own assistant running privately on your phone. | I am your own assistant running privately on your  |
| yes | what is the capital of France? | no tool | reply: I do not have a tool for general knowledge, but I can tell y | I do not have a tool for general knowledge, but I  |
| yes | how do I set a timer on an iPhone? | no tool | reply: I can't give you instructions for an iPhone since I'm runnin | I can't give you instructions for an iPhone since  |
| yes | what can you do? | no tool | reply: I can do a lot of things for you, like set alarms, send text | I can do a lot of things for you, like set alarms, |
