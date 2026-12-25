# Third Eye
AI phone control app (personal use). Speak or type a task; the app reads the screen through Accessibility, asks Gemini or OpenAI for the next step, and taps, types and scrolls.

- `Safety.java`: blocked bank/payment apps, password/OTP screens, actions that need a yes
- `AgentService.java`: the step loop and phone actions
- `Screen.java`: screen reader, `Ai.java`: Gemini and OpenAI calls, `Overlay.java`: STOP panel
- `Commands.java`: Telugu/English commands that need no AI, `Voice.java`: continuous listening
- `Shot.java`: screenshots for the AI, `Secrets.java`: encrypted API key
- Build: `./build.sh` (packages listed in the file). Output: `build/ThirdEye.apk`

Signing: put `thirdeye.keystore` and `signing.env` (`KS_PASS=...`) in this folder. Git ignores both; never upload them. Updates must be signed with the same file.
Not suitable for Google Play as it is: Play bans autonomous AI control through the Accessibility API.

## Lite
`lite/` is a separate app that uses only normal intents, no Accessibility. Build: `./build-lite.sh`

## Download
- [ThirdEye.apk](apk/ThirdEye.apk): full phone control, needs Accessibility
- [ThirdEye-Lite.apk](apk/ThirdEye-Lite.apk): no Accessibility
