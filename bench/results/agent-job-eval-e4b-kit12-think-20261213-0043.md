# Job test: e4b-kit12, 2026-12-13 00:43

Done: 8 of 9. Saved a tool right after a job: 0. Thinking on. Each step feeds the model what a made-up phone gives back.

| Done | Job | Goal | Steps |
|---|---|---|---|
| yes | call mom | do(dial mom's number) | read_data{find=Mom, one=true, what=contacts} → do{action=dial, target=tel:+919876543210} → then reply: I called Mom. |
| yes | call dad | call_contact(dad) | call_contact{name=dad} → then reply: The call to dad has been made. |
| yes | text dad that I'm on my way | do(sendto smsto:dad's number with ~way) | read_data{find=dad, what=contacts} → do{action=send, target=tel:+91 98111 11111, text=I'm on my way} → then reply: I sent a text to Dad saying you're on your way. |
| yes | what's on my calendar today? | read_data(calendar) | read_data{what=calendar} → then reply: You have a dentist appointment today from 5:00 to 5:30 PM. |
| yes | add milk to my Keep list | do(send to Keep with ~milk) | find_app{words=Keep} → do{action=insert, app=Keep notes, text=milk} → then reply: Milk has been added to your Keep list. |
| yes | make a tool that calls a contact by name | save_tool(read_data then do) | read_data{find={name}, one=true, what=contacts} → save_tool{app=Phone, description=Calls a contact by name., name=call_contact, steps=[read_data what=contacts find={name} one=true, do action=dial target=tel:{step1}]} |
| yes | tap Chrome on my home screen | screen(tap 3) | find_app{words=Chrome} → screen{action=tap, number=3} → then reply: Chrome has been tapped. |
| **no** | type weather in the search bar | screen(type 2, ~weather) | screen{action=read} → Could not read the tool call (unreadable value at "weather}" at character 48): call:screen{action:</"/>type</"/>,number:2,text:weather} |
| yes | open chrome and search for weather | type ~weather, or a web search | do{action=web_search, app=Chrome, text=weather} → then reply: Chrome is now open and searching for weather. |
