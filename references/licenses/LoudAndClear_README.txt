Loud and Clear: Gun Sounds  v1.0

281 sound files, 6 of them seamless loops.
WAV: 48 kHz, 24-bit, stereo.  OGG: Vorbis, 48 kHz, stereo, same names and lengths.

THE GUNS (folders 01 to 10)
Pistol, Heavy_Pistol, Revolver, SMG, Rifle, Marksman, Sniper, Shotgun, Machine_Gun, Musket
  <Gun>_Near_01 to 04      you fire it outdoors
  <Gun>_Indoor_01 to 02    you fire it in a room
  <Gun>_Far_01 to 03       somebody fires it far away
  <Gun>_Silenced_01 to 03  pistol, SMG, rifle and sniper only
  <Gun>_Reload             the whole reload in one file
  <Gun>_Mag_Out, _Mag_In, _Slide, _Bolt, _Pump, _Shell_In ...   the same reload step by step
  <Gun>_Dry                no bullets left

FIRING WITHOUT A BREAK (SMG, Rifle, Machine_Gun)
  trigger down:  play <Gun>_Auto_Loop, looped. SMG 14, rifle 11, machine gun 10 shots a second.
  trigger up:    stop the loop, best with a 20 millisecond fade, and play <Gun>_Auto_End at the same moment.
  Minigun:       Minigun_Spin_Up, then Minigun_Fire_Loop, then Minigun_Spin_Down.

OTHER FOLDERS
11_Minigun   12_Handling   13_Bullet_Hits (9 surfaces, 4 each)   14_Fly_By_And_Shells   15_Explosives   16_Feedback
Documentation/Sound_List.csv lists every file with its use, length and level.

NOTES
- For an enemy far away, play Snap_By or Whizz first and the Far shot 0.2 to 1 second later. Sound needs time to arrive.
- Shots start at once. The musket has a short flash of powder first, and the shot follows after 0.07 seconds.
- Near and Indoor shots are loud on purpose. Turn them down in your mixer instead of the rest of the game up.
- Single sounds are levelled on their loudest 100 ms, loops on the whole file. No file peaks above -1 dBTP.
- The guns are general types. None of them imitates a real brand or model.

HOW IT WAS MADE
Every sound is synthesized by Python code that was written with an AI coding assistant: pressure waves, noise,
echoes, small ringing metal parts. No generative audio model, no recordings and no third-party samples were used.
