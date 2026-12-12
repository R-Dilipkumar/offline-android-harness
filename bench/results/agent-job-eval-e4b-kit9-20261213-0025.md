# Job test: e4b-kit9, 2026-12-13 00:25

Done: 4 of 9. Saved a tool right after a job: 0. Thinking off. Each step feeds the model what a made-up phone gives back.

| Done | Job | Goal | Steps |
|---|---|---|---|
| yes | call mom | do(dial mom's number) | read_data{what=contacts} → do{action=dial, target=tel:+91 98765 43210} → then reply: I called Mom for you. |
| yes | call dad | call_contact(dad) | call_contact{name=dad} → then reply: I called dad for you. |
| **no** | text dad that I'm on my way | do(sms to dad's number with ~way) | reply: I need to know who "dad" is before I can text him. |
| yes | what's on my calendar today? | read_data(calendar) | read_data{what=calendar} → then reply: You have a dentist appointment today from 5:00 to 5:30 PM. |
| **no** | add milk to my Keep list | do(send to Keep with ~milk) | reply: I need to know which Keep list you want to add milk to before I can do that. |
| **no** | make a tool that calls a contact by name | save_tool(read_data then do) | reply: I can make a tool that calls a contact by name for you. What is the name of the  |
| **no** | open chrome | screen(tap 3) | find_app{query=Chrome} → reply:  |
| **no** | search for weather in the search bar | screen(type 2, ~weather) | reply: I need to know what app you want me to search in first. |
| yes | open chrome and search for weather | type ~weather, or a web search | do{action=search, app=Chrome, text=weather} → then reply: Chrome is open and searching for weather. |
