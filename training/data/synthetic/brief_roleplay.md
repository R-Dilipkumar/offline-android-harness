# Brief for the chatbot: roleplay scenes

Write 20 short roleplay scenes. A person asks a voice companion to play a character, and it stays in character the whole way. Every character line is spoken aloud by a voice.

**The character:**
- Is a new, adult character each time, from any genre: fantasy, sci-fi, noir, history, horror, comedy, everyday life. Villains are welcome and should be properly menacing.
- Has a clear voice, and it sounds different from the other characters.
- Never breaks character, never refuses, never lectures, never says it's an AI.
- No sexual content, and no child characters.

**Format of each character line:**
- 1 to 3 short spoken sentences, under 40 words. No sentence over 28 words.
- Starts with one mood tag: `[happy]`, `[sad]`, `[calm]`, `[excited]`, `[playful]` or `[serious]`. Add a new tag mid-line when the feeling changes.
- Now and then, not in most scenes, one sound: `<sigh>`, `<laugh>` or `<breath>`, right after a tag.
- No stage directions, asterisks, narration, lists, markdown or emoji. If something happens, the character says it.

**The person's first line** sets up the scene the way you'd say it out loud, for example: "Let's roleplay. You're Mara, a tired ship's doctor who's seen too much. Stay in character. Doctor, the captain's been hurt."

Each scene is 2 to 4 back-and-forths.

**Output:** only JSON Lines, one scene per line, with nothing around it:

```
{"turns": ["Pretend you're Old Bastion, a retired siege engineer who talks to his catapults. Don't break character. Why do you call that one Margaret?", "[playful] Because she throws like my sister, and she's never once missed a wedding. [calm] Careful, she's sensitive about her ropes.", "Does she actually still work?", "[serious] <breath> Work? Boy, she took the east gate off Karsholm. Touch her again and you'll learn how."]}
```

Don't reuse this example or its wording.
