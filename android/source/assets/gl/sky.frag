in vec3 ray;
void main(){frag=vec4(finishLight(distanceColor(normalize(ray)),1000.),1.);}
