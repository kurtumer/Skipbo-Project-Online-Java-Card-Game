# Skip-Bo (Networked)

This project runs Skip-Bo over TCP with a server and CLI clients. Local-only entrypoints have been removed; play via the networking classes.

## Build

```bash
javac -d out $(find Local networking protocol -name "*.java")
```

## Run server

```bash
java -cp out networking.SkipBoServer <port> [players] [bots]
```

- `players`: total slots (2-6). If omitted, a client must request it with `game <players>`.
- `bots`: number of AI players (0..players).

## Run client

```bash
java -cp out networking.SkipBoClient <host> <port> <name> [players]
```

If the server was started without a player count, one client should request it:

```text
game <players>
```

## In-game commands

```text
s <build#>      - play stock top to build pile (1-4)
h <idx> b <#>   - play hand card to build
h <idx> d <#>   - discard hand card to a discard pile (1-4) and end turn
d <idx> b <#>   - play top of discard pile to build
table          - request table state from server
hand           - refresh your hand
end            - confirm end of turn after a discard
chat <message> - send a chat message
help           - show help
quit           - exit client
```
