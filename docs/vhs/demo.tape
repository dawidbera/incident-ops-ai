Output docs/assets/demo.gif
Set Shell "bash"
Set FontSize 14
Set Width 1100
Set Height 620
Set Theme "Catppuccin Mocha"
Set TypingSpeed 40ms

Type "./ops-cli/build/install/ops-cli/bin/ops-cli --help"
Enter
Sleep 1500ms

Type "./ops-cli/build/install/ops-cli/bin/ops-cli analyze-log --help"
Enter
Sleep 1500ms

Type "./gradlew :ops-cli:test :ai-core:test --quiet"
Enter
Sleep 6000ms
