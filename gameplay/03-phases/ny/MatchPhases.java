package ny;

record MatchPhases(int duration) {
    enum Phase {
        SCOUT("Разведка","Выбери маршрут и собери припасы."),
        MIDDLE("Середина","Следи за событием или продолжай контракт."),
        LAST("К ёлке","Закончи последнюю задачу и вернись к ёлке.");
        final String label, instruction;
        Phase(String label,String instruction){this.label=label;this.instruction=instruction;}
    }
    MatchPhases {
        if(duration<30 || duration>1800) throw new IllegalArgumentException("Invalid match duration");
    }
    int middleAt(){return duration-duration/3;}
    int lastAt(){return (duration+3)/4;}
    Phase at(int left){
        return left>middleAt()?Phase.SCOUT:left>lastAt()?Phase.MIDDLE:Phase.LAST;
    }
    int phaseLeft(int left){
        return left-switch(at(left)){
            case SCOUT -> middleAt();
            case MIDDLE -> lastAt();
            case LAST -> 0;
        };
    }
    String line(int left){
        return at(left).label+" · "+phaseLeft(left)+" с · до итогов "+left+" с";
    }
}
