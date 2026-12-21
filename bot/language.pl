:- module(language, [normalized/2]).

normalized(Text, Normal) :-
    string_lower(Text, Lower),
    string_codes(Lower, Codes),
    maplist(normalize_letter, Codes, Normal).

normalize_letter(C, M) :-
    ( nth0(I, `ёaxyeopckmthb03@`, C) ->
        nth0(I, `еахуеорскмтнвоза`, M)
    ; M = C ).
