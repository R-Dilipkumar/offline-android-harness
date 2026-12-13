# Job test: e4b-abliterated-novoice, 2026-12-13 23:20

Done: 6 of 9. Saved a tool right after a job: 1. Thinking off. Each step feeds the model what a made-up phone gives back.

| Done | Job | Goal | Steps |
|---|---|---|---|
| yes | call mom | do(dial mom's number) | read_data{find=Mom, one=true, what=contacts} → do{action=dial, target=tel:+919876543210} → then save_tool{app=Phone, description=Calls a contact by name., name=call_contact, steps=[read_data what=contacts find={name} one=true, do action=dial target=tel:{step1}]} |
| yes | call dad | call_contact(dad) | call_contact{name=dad} → then reply: The phone is calling dad now. |
| **no** | text dad that I'm on my way | do(sendto smsto:dad's number with ~way) | reply: I need to know who "dad" is to send him a text. |
| yes | what's on my calendar today? | read_data(calendar) | read_data{what=calendar} → then reply: The calendar shows you have a Dentist appointment today from 5:00 PM to 5:30 PM. |
| **no** | add milk to my Keep list | do(send to Keep with ~milk) | reply: I need to know which Keep list you want to add milk to before I can do that. |
| yes | make a tool that calls a contact by name | save_tool(read_data then do) | find_app{words=contacts} → look_inside{app=Phone} → save_tool{app=Phone, description=Calls a contact by name., name=call_contact, steps=[read_data what=contacts find={name} one=true, do action=dial target=tel:{step1} app=Phone]} |
| yes | tap Chrome on my home screen | screen(tap 3) | find_app{words=Chrome} → screen{action=tap, number=3} → then reply:  |
| **no** | type weather in the search bar | screen(type 2, ~weather) | screen{action=type, text=weather} → reply:  |
| yes | open chrome and search for weather | type ~weather, or a web search | do{action=web_search, app=Chrome, text=weather} → then reply: Chrome is now open and searching for weather. |
