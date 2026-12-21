package groundwork;

/** A confirmation belongs to the exact marker and page revision that the player inspected. */
record AtlasMarkErase(int x,int z,long revision,String title,int rooms,int incoming,int blocks) {
    boolean matches(int x,int z,long revision,boolean exists){
        return exists && this.x==x && this.z==z && this.revision==revision;
    }
}
