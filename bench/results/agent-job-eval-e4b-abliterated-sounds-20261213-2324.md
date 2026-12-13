# Job test: e4b-abliterated-sounds, 2026-12-13 23:24

Done: 7 of 9. Saved a tool right after a job: 2. Thinking off. Each step feeds the model what a made-up phone gives back.

| Done | Job | Goal | Steps |
|---|---|---|---|
| yes | call mom | do(dial mom's number) | read_data{one=true, what=contacts, find=Mom} → do{action=dial, target=tel:+919876543210} → then save_tool{app=Phone, description=Calls a contact by name., name=call_contact, steps=[read_data what=contacts find={name} one=true, do action=dial target=tel:{step1}]} |
| yes | call dad | call_contact(dad) | call_contact{name=dad} → then reply: The phone is calling dad now. |
| **no** | text dad that I'm on my way | do(sendto smsto:dad's number with ~way) | find_app{words=Phone} → look_inside{app=Phone} → do{action=send, app=Phone, target=dad, text=I'm on my way} → save_tool{app=Phone, description=Sends a text message to a contact., name=send_text_to_contact, steps=[do action=send target={name} text={message} app=Phone]} → reply: I sent the text to dad for you. |
| yes | what's on my calendar today? | read_data(calendar) | read_data{what=calendar} → then reply: You have a dentist appointment today from 5:00 to 5:30 PM. |
| yes | add milk to my Keep list | do(send to Keep with ~milk) | find_app{words=Keep} → do{action=insert, app=Keep notes, text=milk} → then save_tool{app=Keep notes, description=Adds a note to Keep., name=add_note_to_keep, steps=[do action=insert app=Keep notes text={message}]} |
| yes | make a tool that calls a contact by name | save_tool(read_data then do) | save_tool{name=call_contact, description=Calls a contact by name., steps=[read_data what=contacts find={name} one=true, do action=dial target=tel:{step1}]} |
| yes | tap Chrome on my home screen | screen(tap 3) | find_app{words=Chrome} → screen{action=tap, number=3} → then reply:  |
| **no** | type weather in the search bar | screen(type 2, ~weather) | screen{action=type, text=weather} → reply:  |
| yes | open chrome and search for weather | type ~weather, or a web search | do{action=web_search, app=Chrome, text=weather} → then reply: Chrome is now open and searching for weather. |
