# Synthetic data (separate step, not done yet)

**Why:** the public datasets give the right format, but they aren't warm. Real reactions, sorry that sounds meant, and jokes have to be written on purpose. A chatbot writes those chats for us.

**Nothing has been generated.** You choose the chatbot first. Check its terms: many big chatbots limit using their replies to train other models.

**Steps:**
1. Choose the chatbot.
2. Give it `brief_casual.md` or `brief_roleplay.md` (one batch at a time).
3. Save what it writes in `raw/`, as `casual_01.jsonl`, `roleplay_01.jsonl` and so on.
4. Run the import. It throws out refusals, lectures and format mistakes, and tells you how many:
   ```bash
   .venv/Scripts/python.exe -I training/data/synthetic/import_synthetic.py
   ```
5. Rebuild, then check. Synthetic chats go in first, and public data fills up to the target size:
   ```bash
   .venv/Scripts/python.exe -I training/data/build_casual.py
   ```
   ```bash
   .venv/Scripts/python.exe -I training/data/build_roleplay.py
   ```
   ```bash
   .venv/Scripts/python.exe -I training/data/check_data.py
   ```

**How much:** aim for about 800 casual chats and 500 roleplay scenes. Casual matters most, because it's what makes the companion feel human.
