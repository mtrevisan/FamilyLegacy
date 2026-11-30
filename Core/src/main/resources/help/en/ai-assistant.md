# Ask AI

**Ask AI...** (in the palette, Ctrl+Shift+A, under *Tools*) opens a window in which you ask questions about *your own file* to an AI and read the answers next to your work. It is optional: it exists only if the component *AI assistant* (with *AI MCP server* and *AI context*, that it needs) is installed from *Help > Optional Components...*. Without it the application has no such feature at all.

For many people [AI access](ai-access.md) (Claude Desktop or Claude Code reading the file) is enough; this window is for those who want the answer inside the application, next to the record. It changes nothing in your file: what the AI suggests goes to the inbox of the [proposals](assistant.md#review-proposals), and you decide.

## What you can ask

- *Who are the descendants of Giovanni Rossi?*
- *Which ancestors lived in Treviso before 1750?*
- *Which people lack source citations?*
- *Show all the family branches connected to Venice.*
- *Which marriages happened during the Napoleonic period?*

The model does not answer from memory. It turns the question into a **structured search** of your file, the same one of the tool *search* of [AI access](ai-access.md), and **the list of the people found comes from your file, not from the model**: it is shown under the answer, each one a link that opens the record. Where the question has no exact structure (*the Napoleonic period*), the model chooses the years and says which ones; the box **Search the model ran** shows the search, you can change it, and **Search again** runs it without the model. If a name matches several people, the model shows the candidates and asks which one you mean: it never guesses.

If you opened the window while looking at an individual, the first question says so to the model (*I am looking at flef:I12*), so *Who is this?* works. The model can also ask for the context of a person, of a family or of the research, for the evidence of an assertion, for the findings and the conflicts: the same tools as the server, with the same answers.

Every address of a record in an answer (`flef:I12`) is a link, and is checked: if it is not a record of your file, or it is one that may not be named, the answer says so in red and you should not trust the text for it.

## Choosing the provider

At the top of the window:

- **Provider**: *OpenAI (ChatGPT)*, *Anthropic (Claude)*, *Google Gemini*, *DeepSeek*, *GitHub Models (Copilot)*, and, on your computer, *Ollama* and *LM Studio*. Of each the application remembers the address and the model you used.
- **Model**: the model to use. The names change faster than the application, so the one proposed is only where to start: type the one you want.
- **Address**: the address of the service; change it for a service of your own that speaks the same form.
- **API key**: for the services outside your computer. It is **never** written in the file, in its metadata nor in the preferences in clear. If you tick **Keep the key on this computer** the key goes into the secure store of the system (on Windows it is encrypted for your user, on macOS it is in the Keychain, on Linux in the keyring if `secret-tool` is installed); if the system has none, or you do not tick it, the key is asked for in every session.
- **Also give the notes and the other free text**: off by default (see below).

Some honest notes about the names: a *ChatGPT* or *Claude* **subscription** does not include an API key: you need one from the OpenAI platform or the Anthropic console (they are billed apart). *GitHub Copilot* itself has no service that other programs can use; *GitHub Models* is the one of GitHub, and takes a GitHub token. A model that runs on your computer must support tools (*llama3.1* and others do), or it cannot search the file.

## What leaves your computer

For a service outside your computer, what the model reads of your file goes to it. The rules are the ones of [AI access](ai-access.md) and of [Privacy](privacy.md#what-an-ai-is-given): the people who may be living are shown only as *Living*; what you marked restricted or confidential is left out, and so is a national identification number; the notes and the other free text go only if you tick the box. A search never finds the people who may be living.

**Before the first use of each service** the window shows exactly what will be sent (the instructions, the tools the model may call, the conversation and your question) and asks you to confirm. The button **What will be sent...** shows it again at any time. It does not include your key. What the tools read of your file afterwards, when the model calls them, goes back through the same rules.

For a model on your computer (Ollama, LM Studio) **nothing leaves it**, and the living people are shown as they are, because there is nobody to keep them from: the window says so under the provider. Even so a record marked confidential is never given.

## The conversation

The model remembers what you asked before, within the window; **New conversation** forgets it and reads the file again as it is *now* (during a conversation the model sees the file as it was when the conversation began). When the conversation grows too long the oldest questions are forgotten first. **Send** becomes **Cancel** while the model works; **Enter** sends. A message in red tells why an answer did not come (a wrong key, no connection, a model that does not exist). The line at the bottom counts the requests and the tokens of the session: the tokens are what the services bill.

Closing the window (**Esc**) ends the conversation. A line under an answer shows each tool the model asked of your file, so you can see where the answer comes from.

## What it does not do

It does not change the file; it does not decide: it tells facts from inferences, and cites the records. It does not read images yet. The answer is the model's: check the records it cites before you rely on it.
