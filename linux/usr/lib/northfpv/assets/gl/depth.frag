in vec2 uv;
flat in int mat;
void main(){
    if(mat==7)discard;
    if((mat==8||mat==11)&&shrub(uv,mat==8)<0.) discard;
}
