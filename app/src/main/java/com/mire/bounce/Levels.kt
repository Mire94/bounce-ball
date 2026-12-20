package com.mire.bounce

class LevelDef(
    val name: String,
    val rows: Array<String>,
    val theme: Int = 0, // Terrain palette (unchanged)
    val backdrop: Backdrop = Backdrop.FOREST
)

// 12-row tile maps; one character is one tile.
// # terrain / rising ramp \ falling ramp = pass-through ledge
// u,U = shallow rising halves; D,d = shallow falling halves (26.6°)
// ^ floor spikes v ceiling spikes a spinning saw (fixed center)
// ~ water ! lava x pit b automatic spring o ring C checkpoint S start G goal
// Keep markers supported and preserve air space for jumps.
// Ceiling silhouettes and their collision live in TunnelProfiles.kt.
// Authored obstacle courses: alternating tunnels, drop-offs, platforms and hazard fields.
val LEVELS: List<LevelDef> = listOf(
    // 01 — Thornwood Hollow
    LevelDef("Thornwood Hollow", arrayOf(
        "                                              ",
        "                                              ",
        "                                              ",
        "                                              ",
        "                                              ",
        "            o                                 ",
        "                                              ",
        "    o       ^        o      v v  o      o     ",
        "          /####\\                              ",
        " S  ^  ^ /######\\    a   C uUDd  ^ ^    ^ud G ",
        "#################  U###DU###########D  U######",
        "#################~~##################xx#######"
    ), 0, Backdrop.FOREST),
    // 02 — Flooded Culvert
    LevelDef("Flooded Culvert", arrayOf(
        "                                              ",
        "                                              ",
        "                                              ",
        "                                              ",
        "                                              ",
        "                                              ",
        "                  v   v       o               ",
        "      o       o                       o       ",
        "                              ^               ",
        " S    ^       a ud  ^    C   ####\\    ^ud^  G ",
        "##D  U##D   ##########DU###  #####   #########",
        "###~~####~~~###############~~#####~~~#########"
    ), 5, Backdrop.ISLAND),
    // 03 — Rustworks
    LevelDef("Rustworks", arrayOf(
        "                                             ",
        "                                             ",
        "                                             ",
        "                                             ",
        "                                             ",
        "                                             ",
        "               o           v   v  v          ",
        "    o     vvv                o      o        ",
        "               ^                             ",
        " S  a  a      ####   a   C ud^  ^ uda      G ",
        "#########DU#######xxU#################D   U##",
        "##################xx###################xxx###"
    ), 1, Backdrop.CITY),
    // 04 — Hanging Gardens
    LevelDef("Hanging Gardens", arrayOf(
        "                                                       ",
        "                                                       ",
        "                                                       ",
        "                                                       ",
        "                                                       ",
        "            o                                          ",
        "          ======                                       ",
        "    o                o     a            o   o    vv    ",
        "                         /##DU\\        ===             ",
        " S  ^   b            ^  /######\\ C  ==      ^ ^ uUDd G ",
        "#########          U##DU##########D        U###########",
        "#########~~~~~~~~~~################~~~~~~~~############"
    ), 0, Backdrop.FOREST),
    // 05 — Ember Furnace
    LevelDef("Ember Furnace", arrayOf(
        "                                                     ",
        "                                                     ",
        "                                                     ",
        "                                                     ",
        "                                     o               ",
        "                                   ======            ",
        "                           v  v                      ",
        "    o        o               o               o       ",
        "                   ^                                 ",
        " S  ^        aud  ####\\ C    a   b           ^ud^  G ",
        "#######D   U####  #############DU#          U########",
        "########!!!#####!!################!!!!!!!!!!#########"
    ), 2, Backdrop.MOUNTAIN),
    // 06 — Dune Serpents
    LevelDef("Dune Serpents", arrayOf(
        "                                                     ",
        "                                                     ",
        "                                                     ",
        "                                                     ",
        "                   o            o                    ",
        "    o                                                ",
        "                   a            ^ud                  ",
        " S  ^      o     /####\\       /####\\   o       o     ",
        "########\\       /######\\   C /######\\                ",
        "#########\\ ^^  /########  U##########\\ a ^     ^ud G ",
        "#############DU#########~~################D   U######",
        "########################~~#################xxx#######"
    ), 5, Backdrop.ISLAND),
    // 07 — Needle Tunnels
    LevelDef("Needle Tunnels", arrayOf(
        "                                            ",
        "                                            ",
        "                                            ",
        "                                            ",
        "                                            ",
        "                                            ",
        "   v   v  v           v   v   v             ",
        "     o      o           o         o   vv    ",
        "               vvv                          ",
        " S   ^  ^   a       C   ^   ^ud   a uUDd  G ",
        "#########################DU####  U##########",
        "###############################xx###########"
    ), 4, Backdrop.VILLAGE),
    // 08 — Rooftop Switch
    LevelDef("Rooftop Switch", arrayOf(
        "                                                          ",
        "                                                          ",
        "                                                          ",
        "                                                          ",
        "      o                                     o             ",
        "             o                    o       ======          ",
        "      ^          ^     C  o                         o     ",
        "    /####    aud####  ###         a                       ",
        " S /#####   U#######xx### ^     ####    b           ^   G ",
        "#########xxx########xx######D   ####DU###          U#DU###",
        "#########xxx########xx#######xxx#########xxxxxxxxxx#######",
        "#########xxx########xx#######xxx#########xxxxxxxxxx#######"
    ), 1, Backdrop.ROOFTOP),
    // 09 — Coral Platforms
    LevelDef("Coral Platforms", arrayOf(
        "                                                    ",
        "                                                    ",
        "                                                    ",
        "                                                    ",
        "                                                    ",
        "                                 o     o            ",
        "                               =====                ",
        "       o       o      o                ^       o    ",
        "              ===                     ====          ",
        " S     ^  ===     ==  aud C  b              ^ud^  G ",
        "##D   U#DU           U########             #########",
        "###~~~####~~~~~~~~~~~#########~~~~~~~~~~~~~#########"
    ), 5, Backdrop.ISLAND),
    // 10 — Crimson Ramparts
    LevelDef("Crimson Ramparts", arrayOf(
        "                                                           ",
        "                                                           ",
        "                                                           ",
        "            o                                              ",
        "                                                           ",
        "            aud                      o                o G  ",
        "    o     /####\\      o                           ======== ",
        "         /######\\            o       ^       o             ",
        " S  ^^  /########\\    ^   C        /##DU\\                  ",
        "##################   U###### aud  /######\\ ^ ^  b          ",
        "##################!!!###########  ###############          ",
        "##################!!!###########!!###############!!!!!!!!!!"
    ), 2, Backdrop.VILLAGE),
    // 11 — Foundry Shafts
    LevelDef("Foundry Shafts", arrayOf(
        "                                                    ",
        "                                                    ",
        "                                                    ",
        "                                                    ",
        "                     o     o                        ",
        "                   =====                            ",
        "   v   v                   ^                        ",
        "     o       o           ====      v v v  o         ",
        "                                                    ",
        " S   a       ^ud b              C      ud a a     G ",
        "########D   U#####             U##DU##########   ###",
        "#########!!!######!!!!!!!!!!!!!###############!!!###"
    ), 3, Backdrop.CITY),
    // 12 — Canyon Staircase
    LevelDef("Canyon Staircase", arrayOf(
        "                                                   ",
        "                                                   ",
        "                                                   ",
        "              o                                    ",
        "                              o                    ",
        "     o        ^                      o             ",
        "        a    U###             ^ud                  ",
        "     ^ ##DU  #### ^         /####    a        o    ",
        "   ########xx########\\     /#####   U###\\          ",
        " S ########xx#########\\ C /######xxx#####\\ ^  ^  G ",
        "###########xx####################xxx########DU#####",
        "###########xx####################xxx###############"
    ), 4, Backdrop.MOUNTAIN),
    // 13 — Storm Drain
    LevelDef("Storm Drain", arrayOf(
        "                                                   ",
        "                                                   ",
        "                                                   ",
        "                                                   ",
        "                                                   ",
        "                                                   ",
        "          v    v          v  v  v                  ",
        "    v v     o       o       o        o       o     ",
        "                                         vv        ",
        " S uUDd     ^       a   C   ^  ^     aud     ^   G ",
        "########  U####D   U#########DU##   ###############",
        "########~~######~~~##############~~~###############"
    ), 1, Backdrop.CITY),
    // 14 — Moonstone Drop
    LevelDef("Moonstone Drop", arrayOf(
        "                                                           ",
        "                                                           ",
        "                                                           ",
        "    o                                                      ",
        "                      o                   o     o          ",
        " S  ^                                   =====              ",
        "#######\\              ^ud                       a          ",
        "########\\   o       /####\\        o           ====         ",
        "#########\\         /######\\ C                              ",
        "##########\\ a a   /##########D    ^   b            ud^   G ",
        "###############D  ############   U#DU##            ########",
        "################xx############xxx######xxxxxxxxxxxx########"
    ), 3, Backdrop.ROOFTOP),
    // 15 — Volcanic Chimneys
    LevelDef("Volcanic Chimneys", arrayOf(
        "                                                                   ",
        "                                                                   ",
        "                                                                   ",
        "                                                           o       ",
        "                   o                                     ====      ",
        "                 ======                             o              ",
        "                                  v  v v           ====            ",
        "    o       o               o       o       o                      ",
        "                                                                   ",
        " S  ^ ^     a  b            ^   C   ^ud     aud b                G ",
        "#######D   U#DU#          U#############   ######               ###",
        "########!!!#####!!!!!!!!!!##############!!!######!!!!!!!!!!!!!!!###"
    ), 2, Backdrop.MOUNTAIN),
    // 16 — Obsidian Teeth
    LevelDef("Obsidian Teeth", arrayOf(
        "                                                      ",
        "                                                      ",
        "                                                      ",
        "                                                      ",
        "                                                      ",
        "                      o                               ",
        "             v    v                                   ",
        "    o          o      ^ ^       o         vv v  o     ",
        "                    /#####\\                           ",
        " S  ^^  ^^     a   /#######\\ C  a  a ^    uUDd  ^   G ",
        "##########D  U################DU######   ########DU###",
        "###########xx#########################!!!#############"
    ), 4, Backdrop.MOUNTAIN),
    // 17 — Pier Labyrinth
    LevelDef("Pier Labyrinth", arrayOf(
        "                                                         ",
        "                                                         ",
        "                                                         ",
        "                                                         ",
        "                                     o     o             ",
        "                         o        =====                  ",
        "                                           a             ",
        "       o                 ^               ====     o      ",
        "            aud    o   ====                              ",
        " S     ^   ####   ===        C  b               ^ ^    G ",
        "##D   U##  ####             U#DU#              #####  ###",
        "###~~~###~~####~~~~~~~~~~~~~#####~~~~~~~~~~~~~~#####~~###"
    ), 5, Backdrop.ISLAND),
    // 18 — Neon Press
    LevelDef("Neon Press", arrayOf(
        "                                                   ",
        "                                                   ",
        "                                                   ",
        "                                                   ",
        "                                                   ",
        "                                                   ",
        "   v  v   v o             v   v    v               ",
        "     o          vv  o       o           o   vvv    ",
        "            ^                                      ",
        " S   a  a  ######## a   C   ^ ud^       a ud     G ",
        "#########DU########################D   U###########",
        "####################################xxx############"
    ), 3, Backdrop.ROOFTOP),
    // 19 — Viper Valley
    LevelDef("Viper Valley", arrayOf(
        "                                                      ",
        "                                                      ",
        "                                                      ",
        "                                                      ",
        "    o                             o                   ",
        "                  o                                   ",
        " S  ^                             ^          v   v    ",
        "#######\\   o      a a           /##DU   a      o      ",
        "########\\       /#####\\        /#####  U###\\          ",
        "#########\\ ^^ud/#######\\    C /######xx#####\\ud^    G ",
        "########################   U#########xx###############",
        "########################~~~##########xx###############"
    ), 0, Backdrop.FOREST),
    // 20 — Skyline Fault
    LevelDef("Skyline Fault", arrayOf(
        "                                                                  ",
        "                                                                  ",
        "                                                                  ",
        "                                                                  ",
        "      o                   o      o                           o G  ",
        "              o         =====               o            ======== ",
        "      ^ ^                        ^                                ",
        "    /#####    a                ====         a       o             ",
        " S /######   U### ^ud b               C    U#DU\\                  ",
        "##########xxx##########              U##   #####\\ ^ ^  b          ",
        "##########xxx##########xxxxxxxxxxxxxx###xxx##########DU#          ",
        "##########xxx##########xxxxxxxxxxxxxx###xxx#############xxxxxxxxxx"
    ), 1, Backdrop.CITY),
    // 21 — Boiling River
    LevelDef("Boiling River", arrayOf(
        "                                                              ",
        "                                                              ",
        "                                                              ",
        "                                                              ",
        "                                           o                  ",
        "                     o                   ======               ",
        "                              v   v  v                        ",
        "       o             ^          o                   o         ",
        "                 o  ===                                       ",
        " S     ^     a  ===     ==  C ud^  ^ud b            a ^     G ",
        "##D   U##D  ##DU           #############           #####   ###",
        "###!!!####!!####!!!!!!!!!!!#############!!!!!!!!!!!#####!!!###"
    ), 2, Backdrop.VILLAGE),
    // 22 — Crystal Catacombs
    LevelDef("Crystal Catacombs", arrayOf(
        "                                                     ",
        "                                                     ",
        "                                                     ",
        "                                                     ",
        "                                                     ",
        "   v  v v            o                               ",
        "     o                        v   v  v               ",
        "                     ^ ^        o         o   vvv    ",
        " S   ^        vvv  /#####\\                           ",
        "######### a       /#######\\ C   a  aud    ^ uUDd   G ",
        "##############################DU######   U###########",
        "######################################xxx############"
    ), 4, Backdrop.FOREST),
    // 23 — Harbour Wreck
    LevelDef("Harbour Wreck", arrayOf(
        "                                                           ",
        "                                                           ",
        "                                                           ",
        "                           o                               ",
        "                         ====                              ",
        "                    o                                      ",
        "                   ====                   o    v    v      ",
        "   v v v    o                    o                o        ",
        "                                          ^^               ",
        " S          ^ud b                a   C   #####\\ud a      G ",
        "#######D   U#####               U#DU###  ############   ###",
        "########~~~######~~~~~~~~~~~~~~~#######~~############~~~###"
    ), 5, Backdrop.ISLAND),
    // 24 — Sawtooth Heights
    LevelDef("Sawtooth Heights", arrayOf(
        "                                                                ",
        "                                                                ",
        "                                                                ",
        "       o                                                        ",
        "                                                                ",
        "       a a    o                 o                o              ",
        "     /#####\\          o                 o      ======           ",
        "    /#######\\ ^^                ^ ^                      o      ",
        " S /############DU    a       /#####    aud                     ",
        "##################   U###\\ C /######   U###\\ b           ^ ^  G ",
        "##################xxx###############xxx#######          U###DU##",
        "##################xxx###############xxx#######xxxxxxxxxx########"
    ), 0, Backdrop.ROOFTOP),
    // 25 — Inferno Gauntlet
    LevelDef("Inferno Gauntlet", arrayOf(
        "                                                                     ",
        "                                                                     ",
        "                                                                     ",
        "                                                                     ",
        "                       o      o                                 o G  ",
        "                     =====                                  ======== ",
        "            v    v            ^              v   v  v                ",
        "    o         o             ====      o        o      o              ",
        "                                                                     ",
        " S  ^^ ^      a ud b               C  a a      ^  ^   ^ud b          ",
        "########D   U#######              U#DU####   ##############          ",
        "#########!!!########!!!!!!!!!!!!!!########!!!##############!!!!!!!!!!"
    ), 2, Backdrop.MOUNTAIN),
    // 26 — Blackstone Locks
    LevelDef("Blackstone Locks", arrayOf(
        "                                                         ",
        "                                                         ",
        "                                                         ",
        "                                                         ",
        "                                                         ",
        "                            o                            ",
        "   v  v    v                     v   v  v                ",
        "     o       o              ^      o         o    vvv    ",
        "                    vvv    ####\\                         ",
        " S   ^  ^^   aud         C #####\\  a   a     ^ ^ ud    G ",
        "################   U#############DU#####D   U############",
        "################xxx######################xxx#############"
    ), 3, Backdrop.VILLAGE),
    // 27 — Citadel Breach
    LevelDef("Citadel Breach", arrayOf(
        "                                                                     ",
        "                                                                     ",
        "                                                                     ",
        "                                   o                                 ",
        "            o                    ====                           o G  ",
        "    o                       o                               ======== ",
        "            a              ====                                      ",
        " S  ^ ^    ##DU   ^                         v v v o                  ",
        "#######D   ####  ####\\                                               ",
        "########xxx####xx#####\\ b                C ud  ud a a     b          ",
        "########xxx####xx########               U############D   ##          ",
        "########xxx####xx########xxxxxxxxxxxxxxx##############xxx##xxxxxxxxxx"
    ), 1, Backdrop.VILLAGE),
    // 28 — Abyssal Reef
    LevelDef("Abyssal Reef", arrayOf(
        "                                                                ",
        "                                                                ",
        "                                                                ",
        "                                                                ",
        "                                   o      o                     ",
        "                o                =====                          ",
        "                                          ^   v   v  v          ",
        "       o        a       o               ====       o      o     ",
        "            o  ===  o                                           ",
        " S     ^ ^ ===     ===  aud C  b                ^  ^      a   G ",
        "##D   U####            U#####DU#              ######DU   #######",
        "###~~~#####~~~~~~~~~~~~#########~~~~~~~~~~~~~~########~~~#######"
    ), 5, Backdrop.ISLAND),
    // 29 — Summit of Thorns
    LevelDef("Summit of Thorns", arrayOf(
        "                                                                               ",
        "                                                                               ",
        "                                                                               ",
        "    o                                             o                            ",
        "                        o                       ====                      o G  ",
        " S  ^ ^                                    o                          ======== ",
        "########\\               aud               ====              v  v  v            ",
        "#########\\   o        /####   ^                         o        o             ",
        "##########\\          /#####  U###\\                                             ",
        "###########\\ ^^     /######xx#####\\ C  b                a a   ^ud^  b          ",
        "################D   #######xx########DU#               U#############          ",
        "#################!!!#######xx###########xxxxxxxxxxxxxxx##############xxxxxxxxxx"
    ), 4, Backdrop.MOUNTAIN),
    // 30 — The Final Crucible
    LevelDef("The Final Crucible", arrayOf(
        "                                                                                               ",
        "                                                                                               ",
        "                                                                                               ",
        "                                                                  o                            ",
        "                     o                                          ====                      o G  ",
        "                                o                          o                          ======== ",
        "           v    v    ^                        v   v  v    ====                                 ",
        "    o        o     /##DU\\       ^       o       o                       o       o              ",
        "                  /######\\  o  ===  o                                                          ",
        " S  ^ ^      a   /########\\===     ===  a   C   ^  ^ud b                ^ ^     aud b          ",
        "#######D   U###############            U################               #####   ######          ",
        "########!!!################!!!!!!!!!!!!#################!!!!!!!!!!!!!!!#####!!!######!!!!!!!!!!"
    ), 2, Backdrop.ROOFTOP)
)
