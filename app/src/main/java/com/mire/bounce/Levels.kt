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
// Authored obstacle courses: alternating tunnels, drop-offs, platforms and hazard fields.
val LEVELS: List<LevelDef> = listOf(
    // 01 — Thornwood Hollow
    LevelDef("Thornwood Hollow", arrayOf(
        "                           #####              ",
        "                           #####              ",
        "                           #####              ",
        "                           #####              ",
        "                           #####              ",
        "            o              #####              ",
        "                            ###               ",
        "    o       ^        o      v v  o      o     ",
        "          /####\\                              ",
        " S  ^  ^ /######\\    a   C uUDd  ^ ^    ^ud G ",
        "#################  ####DU############  #######",
        "#################~~##################xx#######"
    ), 0, Backdrop.FOREST),
    // 02 — Flooded Culvert
    LevelDef("Flooded Culvert", arrayOf(
        "                 #######                      ",
        "                 #######                      ",
        "                 #######                      ",
        "                 #######                      ",
        "                 #######                      ",
        "                  #####                       ",
        "                  v   v       o               ",
        "      o       o                       o       ",
        "                              ^               ",
        " S    ^       a ud  ^    C   ####\\    ^ud^  G ",
        "###  ####   ##########DU###  #####   #########",
        "###~~####~~~###############~~#####~~~#########"
    ), 5, Backdrop.ISLAND),
    // 03 — Rustworks
    LevelDef("Rustworks", arrayOf(
        "         #####             ########          ",
        "         #####             ########          ",
        "         #####             ########          ",
        "         #####             ########          ",
        "         #####             ########          ",
        "         #####             ########          ",
        "          ###  o           v   v  v          ",
        "    o     vvv                o      o        ",
        "               ^                             ",
        " S  a  a      ####   a   C ud^  ^ uda      G ",
        "#########DU#######xx###################   ###",
        "##################xx###################xxx###"
    ), 1, Backdrop.CITY),
    // 04 — Hanging Gardens
    LevelDef("Hanging Gardens", arrayOf(
        "                                                ####   ",
        "                                                ####   ",
        "                                                ####   ",
        "                                                ####   ",
        "                                                ####   ",
        "            o                                   ####   ",
        "          ======                                 ##    ",
        "    o                o     a            o   o    vv    ",
        "                         /##DU\\        ===             ",
        " S  ^   b            ^  /######\\ C  ==      ^ ^ uUDd G ",
        "#########          ###DU###########        ############",
        "#########~~~~~~~~~~################~~~~~~~~############"
    ), 0, Backdrop.FOREST),
    // 05 — Ember Furnace
    LevelDef("Ember Furnace", arrayOf(
        "                          ######                     ",
        "                          ######                     ",
        "                          ######                     ",
        "                          ######                     ",
        "                          ######     o               ",
        "                           ####    ======            ",
        "                           v  v                      ",
        "    o        o               o               o       ",
        "                   ^                                 ",
        " S  ^        aud  ####\\ C    a   b           ^ud^  G ",
        "########   #####  #############DU#          #########",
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
        "#########\\ ^^  /########  ###########\\ a ^     ^ud G ",
        "#############DU#########~~#################   #######",
        "########################~~#################xxx#######"
    ), 5, Backdrop.ISLAND),
    // 07 — Needle Tunnels
    LevelDef("Needle Tunnels", arrayOf(
        "   ########   #####   #########      ####   ",
        "   ########   #####   #########      ####   ",
        "   ########   #####   #########      ####   ",
        "   ########   #####   #########      ####   ",
        "   ########   #####   #########      ####   ",
        "   ########   #####   #########      ####   ",
        "   v   v  v   #####   v   v   v       ##    ",
        "     o      o  ###      o         o   vv    ",
        "               vvv                          ",
        " S   ^  ^   a       C   ^   ^ud   a uUDd  G ",
        "#########################DU####  ###########",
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
        " S /#####   ########xx### ^     ####    b           ^   G ",
        "#########xxx########xx#######   ####DU###          ##DU###",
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
        "###   ##DU           #########             #########",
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
        "##################   ####### aud  /######\\ ^ ^  b          ",
        "##################!!!###########  ###############          ",
        "##################!!!###########!!###############!!!!!!!!!!"
    ), 2, Backdrop.VILLAGE),
    // 11 — Foundry Shafts
    LevelDef("Foundry Shafts", arrayOf(
        "   ######                         #######           ",
        "   ######                         #######           ",
        "   ######                         #######           ",
        "   ######                         #######           ",
        "   ######            o     o      #######           ",
        "   #####           =====          #######           ",
        "   v   v                   ^       #####            ",
        "     o       o           ====      v v v  o         ",
        "                                                    ",
        " S   a       ^ud b              C      ud a a     G ",
        "#########   ######             ###DU##########   ###",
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
        "        a    ####             ^ud                  ",
        "     ^ ##DU  #### ^         /####    a        o    ",
        "   ########xx########\\     /#####   ####\\          ",
        " S ########xx#########\\ C /######xxx#####\\ ^  ^  G ",
        "###########xx####################xxx########DU#####",
        "###########xx####################xxx###############"
    ), 4, Backdrop.MOUNTAIN),
    // 13 — Storm Drain
    LevelDef("Storm Drain", arrayOf(
        "   #####  ######          #######       ####       ",
        "   #####  ######          #######       ####       ",
        "   #####  ######          #######       ####       ",
        "   #####  ######          #######       ####       ",
        "   #####  ######          #######       ####       ",
        "   #####  ######          #######       ####       ",
        "    ###   v    v          v  v  v       ####       ",
        "    v v     o       o       o        o   ##  o     ",
        "                                         vv        ",
        " S uUDd     ^       a   C   ^  ^     aud     ^   G ",
        "########  ######   ##########DU##   ###############",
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
        "##########\\ a a   /###########    ^   b            ud^   G ",
        "################  ############   ##DU##            ########",
        "################xx############xxx######xxxxxxxxxxxx########"
    ), 3, Backdrop.ROOFTOP),
    // 15 — Volcanic Chimneys
    LevelDef("Volcanic Chimneys", arrayOf(
        "                                  ######                           ",
        "                                  ######                           ",
        "                                  ######                           ",
        "                                  ######                   o       ",
        "                   o              ######                 ====      ",
        "                 ======           ######            o              ",
        "                                  v  v v           ====            ",
        "    o       o               o       o       o                      ",
        "                                                                   ",
        " S  ^ ^     a  b            ^   C   ^ud     aud b                G ",
        "########   ##DU#          ##############   ######               ###",
        "########!!!#####!!!!!!!!!!##############!!!######!!!!!!!!!!!!!!!###"
    ), 2, Backdrop.MOUNTAIN),
    // 16 — Obsidian Teeth
    LevelDef("Obsidian Teeth", arrayOf(
        "             ######                      ######       ",
        "             ######                      ######       ",
        "             ######                      ######       ",
        "             ######                      ######       ",
        "             ######                      ######       ",
        "             ######   o                  ######       ",
        "             v    v                       ####        ",
        "    o          o      ^ ^       o         vv v  o     ",
        "                    /#####\\                           ",
        " S  ^^  ^^     a   /#######\\ C  a  a ^    uUDd  ^   G ",
        "###########  #################DU######   ########DU###",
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
        "###   ###  ####             ##DU#              #####  ###",
        "###~~~###~~####~~~~~~~~~~~~~#####~~~~~~~~~~~~~~#####~~###"
    ), 5, Backdrop.ISLAND),
    // 18 — Neon Press
    LevelDef("Neon Press", arrayOf(
        "   ########    ####       ##########       #####   ",
        "   ########    ####       ##########       #####   ",
        "   ########    ####       ##########       #####   ",
        "   ########    ####       ##########       #####   ",
        "   ########    ####       ##########       #####   ",
        "   ########    ####       ##########       #####   ",
        "   v  v   v o   ##        v   v    v        ###    ",
        "     o          vv  o       o           o   vvv    ",
        "            ^                                      ",
        " S   a  a  ######## a   C   ^ ud^       a ud     G ",
        "#########DU#########################   ############",
        "####################################xxx############"
    ), 3, Backdrop.ROOFTOP),
    // 19 — Viper Valley
    LevelDef("Viper Valley", arrayOf(
        "                                             ######   ",
        "                                             ######   ",
        "                                             ######   ",
        "                                             ######   ",
        "    o                             o          ######   ",
        "                  o                          #####    ",
        " S  ^                             ^          v   v    ",
        "#######\\   o      a a           /##DU   a      o      ",
        "########\\       /#####\\        /#####  ####\\          ",
        "#########\\ ^^ud/#######\\    C /######xx#####\\ud^    G ",
        "########################   ##########xx###############",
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
        " S /######   #### ^ud b               C    ##DU\\                  ",
        "##########xxx##########              ###   #####\\ ^ ^  b          ",
        "##########xxx##########xxxxxxxxxxxxxx###xxx##########DU#          ",
        "##########xxx##########xxxxxxxxxxxxxx###xxx#############xxxxxxxxxx"
    ), 1, Backdrop.CITY),
    // 21 — Boiling River
    LevelDef("Boiling River", arrayOf(
        "                              ########                        ",
        "                              ########                        ",
        "                              ########                        ",
        "                              ########                        ",
        "                              ########     o                  ",
        "                     o        ########   ======               ",
        "                              v   v  v                        ",
        "       o             ^          o                   o         ",
        "                 o  ===                                       ",
        " S     ^     a  ===     ==  C ud^  ^ud b            a ^     G ",
        "###   ####  ##DU           #############           #####   ###",
        "###!!!####!!####!!!!!!!!!!!#############!!!!!!!!!!!#####!!!###"
    ), 2, Backdrop.VILLAGE),
    // 22 — Crystal Catacombs
    LevelDef("Crystal Catacombs", arrayOf(
        "   ######    #####            ########       #####   ",
        "   ######    #####            ########       #####   ",
        "   ######    #####            ########       #####   ",
        "   ######    #####            ########       #####   ",
        "   ######    #####            ########       #####   ",
        "   v  v v    #####   o        ########       #####   ",
        "     o       #####            v   v  v        ###    ",
        "              ###    ^ ^        o         o   vvv    ",
        " S   ^        vvv  /#####\\                           ",
        "######### a       /#######\\ C   a  aud    ^ uUDd   G ",
        "##############################DU######   ############",
        "######################################xxx############"
    ), 4, Backdrop.FOREST),
    // 23 — Harbour Wreck
    LevelDef("Harbour Wreck", arrayOf(
        "   #####                                       ######      ",
        "   #####                                       ######      ",
        "   #####                                       ######      ",
        "   #####                   o                   ######      ",
        "   #####                 ====                  ######      ",
        "   #####            o                          ######      ",
        "   #####           ====                   o    v    v      ",
        "   v v v    o                    o                o        ",
        "                                          ^^               ",
        " S          ^ud b                a   C   #####\\ud a      G ",
        "########   ######               ##DU###  ############   ###",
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
        "##################   ####\\ C /######   ####\\ b           ^ ^  G ",
        "##################xxx###############xxx#######          ####DU##",
        "##################xxx###############xxx#######xxxxxxxxxx########"
    ), 0, Backdrop.ROOFTOP),
    // 25 — Inferno Gauntlet
    LevelDef("Inferno Gauntlet", arrayOf(
        "            ######                           ########                ",
        "            ######                           ########                ",
        "            ######                           ########                ",
        "            ######                           ########                ",
        "            ######     o      o              ########           o G  ",
        "            ######   =====                   ########       ======== ",
        "            v    v            ^              v   v  v                ",
        "    o         o             ====      o        o      o              ",
        "                                                                     ",
        " S  ^^ ^      a ud b               C  a a      ^  ^   ^ud b          ",
        "#########   ########              ##DU####   ##############          ",
        "#########!!!########!!!!!!!!!!!!!!########!!!##############!!!!!!!!!!"
    ), 2, Backdrop.MOUNTAIN),
    // 26 — Blackstone Locks
    LevelDef("Blackstone Locks", arrayOf(
        "   #########       #####         ########        #####   ",
        "   #########       #####         ########        #####   ",
        "   #########       #####         ########        #####   ",
        "   #########       #####         ########        #####   ",
        "   #########       #####         ########        #####   ",
        "   #########       #####    o    ########        #####   ",
        "   v  v    v       #####         v   v  v         ###    ",
        "     o       o      ###     ^      o         o    vvv    ",
        "                    vvv    ####\\                         ",
        " S   ^  ^^   aud         C #####\\  a   a     ^ ^ ud    G ",
        "################   ##############DU######   #############",
        "################xxx######################xxx#############"
    ), 3, Backdrop.VILLAGE),
    // 27 — Citadel Breach
    LevelDef("Citadel Breach", arrayOf(
        "                                           ######                    ",
        "                                           ######                    ",
        "                                           ######                    ",
        "                                   o       ######                    ",
        "            o                    ====      ######               o G  ",
        "    o                       o              ######           ======== ",
        "            a              ====             #####                    ",
        " S  ^ ^    ##DU   ^                         v v v o                  ",
        "########   ####  ####\\                                               ",
        "########xxx####xx#####\\ b                C ud  ud a a     b          ",
        "########xxx####xx########               ##############   ##          ",
        "########xxx####xx########xxxxxxxxxxxxxxx##############xxx##xxxxxxxxxx"
    ), 1, Backdrop.VILLAGE),
    // 28 — Abyssal Reef
    LevelDef("Abyssal Reef", arrayOf(
        "                                              ########          ",
        "                                              ########          ",
        "                                              ########          ",
        "                                              ########          ",
        "                                   o      o   ########          ",
        "                o                =====        ########          ",
        "                                          ^   v   v  v          ",
        "       o        a       o               ====       o      o     ",
        "            o  ===  o                                           ",
        " S     ^ ^ ===     ===  aud C  b                ^  ^      a   G ",
        "###   #####            ######DU#              ######DU   #######",
        "###~~~#####~~~~~~~~~~~~#########~~~~~~~~~~~~~~########~~~#######"
    ), 5, Backdrop.ISLAND),
    // 29 — Summit of Thorns
    LevelDef("Summit of Thorns", arrayOf(
        "                                                            #######            ",
        "                                                            #######            ",
        "                                                            #######            ",
        "    o                                             o         #######            ",
        "                        o                       ====        #######       o G  ",
        " S  ^ ^                                    o                #######   ======== ",
        "########\\               aud               ====              v  v  v            ",
        "#########\\   o        /####   ^                         o        o             ",
        "##########\\          /#####  ####\\                                             ",
        "###########\\ ^^     /######xx#####\\ C  b                a a   ^ud^  b          ",
        "#################   #######xx########DU#               ##############          ",
        "#################!!!#######xx###########xxxxxxxxxxxxxxx##############xxxxxxxxxx"
    ), 4, Backdrop.MOUNTAIN),
    // 30 — The Final Crucible
    LevelDef("The Final Crucible", arrayOf(
        "           ######                             ########                                         ",
        "           ######                             ########                                         ",
        "           ######                             ########                                         ",
        "           ######                             ########            o                            ",
        "           ######    o                        ########          ====                      o G  ",
        "           ######               o             ########     o                          ======== ",
        "           v    v    ^                        v   v  v    ====                                 ",
        "    o        o     /##DU\\       ^       o       o                       o       o              ",
        "                  /######\\  o  ===  o                                                          ",
        " S  ^ ^      a   /########\\===     ===  a   C   ^  ^ud b                ^ ^     aud b          ",
        "########   ################            #################               #####   ######          ",
        "########!!!################!!!!!!!!!!!!#################!!!!!!!!!!!!!!!#####!!!######!!!!!!!!!!"
    ), 2, Backdrop.ROOFTOP)
)
