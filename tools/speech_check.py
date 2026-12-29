"""Speaks sample commands with a synthetic voice and checks the recogniser hears them. Usage: speech_check.py MODEL_DIR grammar.json (written by the core tests)"""
import json, re, subprocess, sys, vosk
vosk.SetLogLevel(0 if "-v" in sys.argv else -1)
grammar = open(sys.argv[2]).read()
model = vosk.Model(sys.argv[1])
def hear(text, voice, speed="140"):
    pcm = subprocess.run(f'espeak-ng -v {voice} -s {speed} --stdout "{text}" | ffmpeg -loglevel error -i - -af "adelay=300,apad=pad_dur=0.8" -ar 16000 -ac 1 -f s16le -', shell=True, capture_output=True).stdout
    r = vosk.KaldiRecognizer(model, 16000, grammar); r.SetWords(True)
    out = [json.loads(r.Result())] if r.AcceptWaveform(pcm) else []
    out.append(json.loads(r.FinalResult()))
    return " ".join(o["text"] for o in out if o["text"]), min([w["conf"] for o in out for w in o.get("result", [])] or [0])
good = ["play three", "play three on five", "play seven on enemy two", "play four on face", "five attacks enemy three", "attack nine enemy eleven",
        "seven attacks face", "hero power", "hero power on enemy six", "end turn", "yes", "read four", "read enemy thirteen", "close", "cards",
        "choose two", "confirm", "squares", "forty two", "tap", "press", "drag", "adjust board", "adjust cards", "finished", "stop listening", "start listening"]
bad = ["oh look at you little one", "are you finished drinking", "can you bring me some water please", "what a lovely day it is today", "shall we change your nappy"]
for v in ("en-us", "en-gb", "en-us+f3"):
    res = [(t, *hear(t, v)) for t in good]
    print(v, sum(t == h for t, h, _ in res), "/", len(res), [r for r in res if r[0] != r[1]], "min conf", min(c for t, h, c in res if t == h))
for t in bad: print("chatter:", t, "->", hear(t, "en-us"))
