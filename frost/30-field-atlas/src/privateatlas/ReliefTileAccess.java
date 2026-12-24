package privateatlas;


public interface ReliefTileAccess {
    void frostSurveyPosition(ReliefField relief,int x,int z,int step);
    ReliefField frostRelief();
    int frostSampleX();
    int frostSampleZ();
    int frostSampleStep();
}
