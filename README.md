# mini-redis-java

A small Redis-compatible server written in Java from scratch, built as part of a
6-month "build it from scratch" challenge. It works with the real `redis-cli`.

## Status

| Feature | Status |
|---------|--------|
| TCP server with Java NIO Selector (many clients, one thread) | Done |
| RESP decoder (handles partial and pipelined commands) | Done |
| RESP encoder (simple string, error, bulk string, integer, null) | Done |
| PING, ECHO | Done |
| GET, SET (NX, XX, EX, PX), DEL, EXISTS, DBSIZE | Done |
| Key expiry: lazy + active, EXPIRE, PEXPIRE, TTL, PTTL, PERSIST | Done |
| INCR, lists, hashes, sets | Week 3 |
| Persistence, pub/sub | Week 4 |

## Requirements

- Java 21
- Maven
- redis-cli (optional, for testing)

## Run

    mvn -q compile
    java -cp target/classes Server          # port 6379
    java -cp target/classes Server 6380     # custom port

## Try it

    redis-cli SET name rushi            ->  OK
    redis-cli GET name                  ->  "rushi"
    redis-cli SET temp x EX 5           ->  OK
    redis-cli TTL temp                  ->  (integer) 5
    redis-cli DEL name                  ->  (integer) 1

Use `redis-cli -p 6380 ...` if you started it on another port.

## Test

    mvn test

## How it works

    redis-cli --> Server (NIO Selector) --> RespDecoder --> CommandHandler --> Store
                                                                  |
                                                            RespEncoder --> reply

| File | Job |
|------|-----|
| Server.java | Accepts clients, buffers bytes, runs the loop, sweeps expired keys every 100 ms |
| RespDecoder.java | Turns RESP bytes into a command list, or null if incomplete |
| CommandHandler.java | Map of command name to handler method |
| Store.java | In-memory key-value map with expiry times |
| RespEncoder.java | Builds RESP replies |

## What I learned

- RESP uses `*N` for arrays and `$N` for N-byte strings.
- One thread with a Selector can serve many clients, so no locks are needed.
- Lazy expiry removes a dead key when it is read. Active expiry removes dead keys on a timer.
- An injectable clock makes time-based code easy to test.

## Log

See LOG.md for the day-by-day build log.
