:- module(insults, [insult/2]).
:- use_module(language, [normalized/2]).
:- use_module(library(pcre)).

insult(Text, Members) :-
    re_replace("(?i)https?://[^\\s]+"/g, " ", Text, Plain),
    re_replace("(^|\\s)@"/g, " ", Plain, Unmarked),
    canonical(Unmarked, Normal),
    maplist(canonical, Members, Names),
    once((tokens(Normal, Words), abusive(Words, Names)
         ; re_replace("[.*_~|/-]+"/g, "", Normal, Compact),
           Compact \== Normal, tokens(Compact, Joined), abusive(Joined, Names))).

canonical(Text, Result) :-
    normalized(Text, Codes),
    string_codes(S, Codes),
    re_replace("[\\x{200B}-\\x{200D}\\x{FEFF}]"/g, "", S, Visible),
    re_replace("([а-я])\\1+"/g, "$1", Visible, Result).

tokens(S, Words) :-
    re_replace("[^а-яa-z0-9_-]+"/g, " ", S, Clean),
    split_string(Clean, " ", " ", Words).

abusive([W], _) :- phrase(adjective,[W]).
abusive(Words, Names) :- scan(Words, "", Names).

scan([W|Ws], Prev, Names) :-
    ( \+ exception(Prev, W, Ws),
      phrase(attack(Names), [W|Ws], _)
    ; scan(Ws, W, Names) ).

exception(Prev, _, _) :-
    memberchk(Prev, ["не","ни","я","мы","слово","слова","словом","обзывай","называй",
                     "назвал","назвали","называют","роман","книга","фильм","игра","в","про"]).
exception(_,"идиот",["достоевского"|_]).
exception(_,"дурак",["карточная"|_]).

attack(_) --> epithet.
attack(_) --> ["заткнись"] | ["заткнитесь"] | ["завали","рот"] | ["закрой","пасть"].
attack(_) --> ["пошел","на","хуй"] | ["иди","на","хуй"] | ["иди","нахуй"] | ["пошла","нахуй"] | ["пошел","нахуй"].
attack(Names) --> target(Names), fillers, directed.
attack(Names) --> directed, target(Names).
attack(Names) --> adjective, target(Names).
attack(_) --> ["ну"], fillers, directed, end.
attack(_) --> adjective, [W], {ambiguous(W)}.
attack(_) --> ["пошли","нахуй"] | ["иди","в","жопу"] | ["закрой","рот"].

target(Names) --> [N], {memberchk(N,["ты","вы","он","она","они"|Names])}.
fillers --> [F], {memberchk(F,["же","вообще","просто","такой","такая","такие","ну","и",
                               "еще","тот","че","чо","чего","сам","сама","самый","самая","полный","полная",
                               "прям","реально","совсем","что","за","слишком","как","настоящий",
                               "настоящая","все","тут","очень","какой","какая","какие"])}, !, fillers.
fillers --> [].

directed --> epithet.
directed --> [W], {ambiguous(W)}.
directed --> adjective, boundary.
directed --> ["дно"] | ["никто"] | ["пустое","место"] | ["без","мозгов"].
boundary --> end.
boundary --> [W], {memberchk(W,["что","че","чтоли","или","же","вообще","просто","блин","реально","совсем","да","нет"])}.
end([], []).

epithet --> [W], {slur(W)}.
epithet --> initials(14, Cs), {length(Cs,N), N >= 3, string_codes(W,Cs), slur(W)}.
initials(N,[C|Cs]) --> [W], {N > 0, string_codes(W,[C]), Next is N-1}, initials(Next,Cs).
initials(_,[]) --> [].

adjective --> [W], {re_match("^(туп|глуп|убог|безмозгл|кончен|отстал|отбит|дегенеративн|недалек|тупоголов|дебильн|тупорыл|ничтожн|бестолков|жалк|мерзк|никчемн|бесполезн|уебищн)(ой|ый|ий|ая|ое|ые|ие|а|ы)?$", W)}.

ambiguous(W) :-
    re_match("^(клоун(ы|ом)?|крыса|крысы|козел|козлы|баран(ы)?|осел|ослы|пес|псина|свинья|свиньи|овца|овцы|дуб|тормоз|тормоза|мусор|помойка|овощ|животное|животные|петух|петухи|чмо|червь|говно|шлюха|сука|собака|ноль)$", W).

slur(W) :-
    re_match("^(идиот|дебил|кретин|дегенерат|имбецил|имбицил|даун|олигофрен|долбоящер|болван|балбес|остолоп|лузер|урод|долбоеб|долбаеб|долбойоб|еблан|гандон|гондон|пидор|пидар|пидорас|пидарас|пидр|хуесос|задрот|дебилоид|токсик)(а|у|ом|ы|ов|ам|ами|е|ка|ки|ку|кой|ина|ину)?$", W).
slur(W) :-
    re_match("^(дурак|лох|мудак|говнюк|нуб|шизик|неудачник|слабак|чмошник|дебильник|сосунок|придурочек)(а|у|ом|и|ов|ам|ами|е)?$", W).
slur(W) :-
    re_match("^(придур|вырод|ублюд|недоум|подон|уеб|дурач|мудач)(ок|к(а|у|ом|и|ов|ам|ами|е))$", W).
slur(W) :-
    re_match("^(дур|дурищ|тупиц|гнид|падл|мудил|шлюх|шалав|проститутк|сучк|скотин|лошар|лохушк|дурил|мразот)(а|ы|и|у|ой|е)$", W).
slur(W) :-
    re_match("^(дурачина|дурень|дурни|твар[ьи]|мраз[ьи]|сволоч[ьи]|мерзав(ец|ка|цы)|ничтожество|чмо|уебище|тупорыл[ао]|позорище|отброс(ы)?|тупень|придурошный|убожество|долбень|тупарь|бездарь|бездарность|уродец|мудило|хуйло|падло|сучара|уродина|лохуша|говноед|мразина|гаденыш|чмырь)$", W).
slur(W) :- transliterations(Words), memberchk(W,Words).

:- table transliterations/1.
transliterations(Words) :-
    maplist(canonical, ["idiot","debil","durak","dura","pridurok","loh","lox","mudak",
                        "dolboeb","moron","loser","asshole","bitch","dumbass"], Words).
