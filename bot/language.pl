:- module(language, [offensive/1, normalized/2]).
:- use_module(library(pcre)).

normalized(Text, Normal) :-
    string_lower(Text, Lower),
    string_codes(Lower, Codes),
    maplist(normalize_letter, Codes, Normal).

offensive(Text) :-
    normalized(Text, Normal),
    once((phrase(contains_bad_word, Normal, _)
         ; string_codes(S, Normal),
           re_replace("[.*_~-]+"/g, "", S, Joined),
           string_codes(Joined, Compact),
           Compact \== Normal,
           phrase(contains_bad_word, Compact, _))).

normalize_letter(C, M) :-
    ( nth0(I, `ёaxyeopckmthb03@`, C) ->
        nth0(I, `еахуеорскмтнвоза`, M)
    ; M = C ).

contains_bad_word --> word(W), !, ({ banned(W) } ; contains_bad_word).
contains_bad_word --> [_], contains_bad_word.

word(W) --> letter(C), letters(Cs), { string_codes(W, [C|Cs]) }.
letter(C) --> [C], { code_type(C, alnum) }.
letters([C|Cs]) --> letter(C), !, letters(Cs).
letters([]) --> [].

banned(W) :-
    re_match("^(б+л+я+(д+ь?|т+ь?|дск(ий|ая|ое|ие)|ди)?|с+у+к+(а+|и|ой|у)|мудак(и|а|ом)?)$", W).
banned(W) :-
    re_match("^(на|по|ни|о|за|до)?х+у+(й+|я+|е(ть|л[аи]?|во|та|вый|вая|вое|вые|м)?|ю|и|йн(я|ю|ей|и))$", W).
banned(W) :-
    re_match("^(рас|за|на|от|до)?п+и+з+д+(а+|у|е|ой|ы|ец+|еть|ит|ишь|юк|ат(ый|о|ая))$", W).
banned(W) :-
    re_match("^(за|вы|по|на|от|у|про|разъ|подъ|съ|до|пере)?е+б+(а+ть|ал[аио]?|ан(ый|ая|ое|ые|уть|ул[аи]?)|ло|ись|у|ет|ешь|ут|уч(ий|ая|ее)|аться)$", W).
